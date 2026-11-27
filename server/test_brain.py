import json
import unittest
from jsonschema import Draft202012Validator
from pydantic import ValidationError
from server.main import ROOT
from server.sarthi.contracts import Choice, Observation, Plan, Suggestion, Verify
from server.sarthi.core.planner import choose, plan, validate
from server.sarthi.core.screen import controls
from server.sarthi.core.verifier import verify
from server.sarthi.session import Session


class TestProvider:
    name = "test"

    def __init__(self, *answers):
        self.answers = list(answers)
        self.calls = []

    def suggest(self, goal, elements, history, hint, language):
        self.calls.append((goal, elements, history, hint))
        answer = self.answers.pop(0)
        if isinstance(answer, Exception):
            raise answer
        return answer


class BrainTests(unittest.TestCase):
    def setUp(self):
        self.sample = json.loads((ROOT / "protocol/examples/turn.json").read_text())
        self.request = Plan(goal="Search", screen=self.sample["screen"])

    def test_grounding_and_language(self):
        for lang in ("en-IN", "hi-IN", "ta-IN"):
            result = plan(self.request.model_copy(update={"language": lang}))
            self.assertEqual(result.step.target, "n1")
            self.assertIn("Search", result.step.say)
            self.assertEqual(result.provider, "keyless")

    def test_ambiguous_and_absent(self):
        double = self.request.screen.elements[0].model_copy(update={"id": "alt"})
        self.request.screen.elements.append(double)
        self.assertEqual(plan(self.request).step.choices, ["n1", "alt"])
        self.request.goal = "unrecognizable"
        self.assertEqual(plan(self.request).step.kind, "ASK_CLARIFY")

    def test_duplicate_and_invisible(self):
        self.sample["screen"]["elements"].append(self.sample["screen"]["elements"][0])
        with self.assertRaises(ValidationError):
            Plan(goal="x", screen=self.sample["screen"])
        self.request.screen.elements[0].bounds = (0, 0, 0, 4)
        self.assertEqual(plan(self.request).step.kind, "ASK_CLARIFY")

    def test_sensitive_and_hidden_never_call_provider(self):
        provider = TestProvider()
        self.request.mode = "ollama"
        self.request.goal = "Enter my OTP"
        self.assertEqual(plan(self.request, provider).detail, "sensitive")
        self.request.goal = "ordinary goal"
        self.request.screen.hidden = True
        self.assertEqual(plan(self.request, provider).detail, "unreadable")
        self.request.screen.hidden = False
        self.request.screen.elements[0].password = True
        self.assertEqual(plan(self.request, provider).step.kind, "CANNOT_HELP")
        self.assertEqual(provider.calls, [])

    def test_invalid_provider_retry(self):
        valid = {"kind": "GUIDE_TAP", "target": "n1", "expect": {"predicate": "screen_changed"}}
        provider = TestProvider(dict(valid, target="invented"), valid)
        self.request.mode = "ollama"
        decision = plan(self.request, provider)
        self.assertEqual((decision.provider, decision.attempts), ("test", 2))

    def test_failure_falls_back(self):
        self.request.mode = "ollama"
        for provider in (TestProvider(TimeoutError()), TestProvider({}, {}), None):
            result = plan(self.request, provider)
            self.assertEqual((result.step.target, result.detail), ("n1", "provider_fallback"))

    def test_mismatched_action_and_choices(self):
        elements = controls(self.request.screen)
        for data in [{"kind":"GUIDE_TYPE","target":"n1","expect":{"predicate":"ime_visible"}},
                     {"kind":"GUIDE_TAP","target":"n1"},
                     {"kind":"WAIT","target":"n1"}, {"kind":"ASK_CHOICE","choices":["n1","n1"]},
                     {"kind":"ASK_CHOICE","choices":["n1","missing"]}]:
            with self.assertRaises(ValueError):
                validate(Suggestion(**data), elements)

    def test_minimization_and_label_inheritance(self):
        parent = self.request.screen.elements[0]
        parent.label = ""
        child = parent.model_copy(update={"parent": parent.id, "id":"child", "label":"Find", "clickable":False})
        self.request.screen.elements.append(child)
        field = self.request.screen.elements[1]
        field.editable, field.label = True, "somebody@example.com"
        self.request.goal = "Find somebody@example.com"
        self.request.mode = "ollama"
        provider = TestProvider({"kind":"ASK_CLARIFY"})
        plan(self.request, provider)
        goal, elements, *_ = provider.calls[0]
        self.assertNotIn("@", goal)
        self.assertEqual(elements[0].label, "Find")
        self.assertFalse(any("@" in e.label for e in elements))

    def test_verifier(self):
        original = Verify(before=self.sample["screen"], step=self.sample["step"], observation=self.sample["observation"])
        self.assertEqual(verify(original), "EXPECTED_MET")
        for updates, expected in [
            ({"package":"other"}, "LEFT_APP"), ({"dialog":True}, "INTERRUPTION"), ({"sensitive":True},"SCREEN_BLOCKED")]:
            case = original.model_copy(deep=True)
            case.observation.screen = case.observation.screen.model_copy(update=updates)
            self.assertEqual(verify(case), expected)
        original.observation.user_action.element_id = "n3"
        self.assertEqual(verify(original), "UNEXPECTED_SAME_APP")
        original.observation.screen = original.before
        original.observation.user_action.element_id = "n1"
        self.assertEqual(verify(original), "TAPPED_TARGET_PENDING")
        original.observation.user_action = None
        self.assertEqual(verify(original), "NO_CHANGE")
        original.observation.after_step = "obsolete"
        self.assertEqual(verify(original), "STALE_STEP")

    def test_same_content_with_new_ids_does_not_advance(self):
        outcome = Verify(before=self.sample["screen"], step=self.sample["step"], observation=self.sample["observation"])
        outcome.observation.screen = outcome.before.model_copy(deep=True)
        outcome.observation.screen.snapshot_id = "new"
        outcome.observation.screen.elements[0].id = "new-id"
        outcome.observation.user_action = None
        outcome.step.expect.predicate = "screen_changed"
        self.assertEqual(verify(outcome), "NO_CHANGE")

    def test_session_observation_and_stale_replay(self):
        session = Session()
        first = session.turn(self.request, None)
        obs = Observation.model_validate(self.sample["observation"])
        obs.after_step = first["step"]["step_id"]
        self.assertEqual(session.observe(obs, None)["verdict"], "EXPECTED_MET")
        with self.assertRaises(ValueError):
            session.observe(obs, None)

    def test_current_choice_and_published_schema(self):
        self.request.screen.elements[1].label = "Search"
        decision = plan(self.request)
        choice = Choice(goal=self.request.goal, screen=self.request.screen, step=decision.step, selected_id="n2")
        selected = choose(choice)
        self.assertEqual((selected.provider, selected.step.target), ("user", "n2"))
        schema = json.loads((ROOT / "protocol/schemas/turn.v1.json").read_text())
        for step in (decision.step, selected.step):
            Draft202012Validator(schema).validate(dict(self.sample, step=step.model_dump(by_alias=True)))
        choice.selected_id = "n3"
        with self.assertRaises(ValueError):
            choose(choice)
        choice.screen.snapshot_id = "different"
        with self.assertRaises(ValueError):
            choose(choice)

    def test_wrong_gesture_and_already_open_keyboard(self):
        case = Verify(before=self.sample["screen"], step=self.sample["step"], observation=self.sample["observation"])
        case.observation.user_action.type = "scroll"
        self.assertEqual(verify(case), "UNEXPECTED_SAME_APP")
        case.observation.user_action.type = "click"
        case.before.ime_visible = True
        self.assertEqual(verify(case), "UNEXPECTED_SAME_APP")

    def test_goal_follows_label_after_ids_and_order_change(self):
        self.request.screen.elements.reverse()
        for index, element in enumerate(self.request.screen.elements):
            element.id = f"fresh-{index}"
        self.assertEqual(plan(self.request).step.target, "fresh-2")

    def test_wrong_app_and_return_use_actual_origin(self):
        state = Session()
        first = state.turn(self.request, None)["step"]
        away = self.request.screen.model_copy(update={"package":"other", "snapshot_id":"away"})
        reply = state.observe(Observation(after_step=first["step_id"], screen=away), None)
        self.assertEqual((reply["verdict"], reply["step"]["kind"]), ("LEFT_APP", "GUIDE_BACK"))
        reply = state.observe(Observation(after_step=reply["step"]["step_id"], screen=self.request.screen), None)
        self.assertEqual((reply["verdict"], reply["step"]["target"]), ("EXPECTED_MET", "n1"))

    def test_unrelated_change_pending_tap_and_dialog(self):
        for snapshot, action, expected in [("changed",None,"UNEXPECTED_SAME_APP"),
                                          ("pending",{"type":"click","element_id":"n1"},"TAPPED_TARGET_PENDING"),
                                          ("dialog",None,"INTERRUPTION")]:
            state = Session()
            first = state.turn(self.request, None)["step"]
            fresh = self.request.screen.model_copy(deep=True)
            fresh.snapshot_id = snapshot
            if snapshot == "changed":
                fresh.elements = fresh.elements[1:]
            fresh.dialog = snapshot == "dialog"
            reply = state.observe(Observation(after_step=first["step_id"], screen=fresh, user_action=action), None)
            self.assertEqual(reply["verdict"], expected)
            if snapshot == "pending":
                fresh.elements = fresh.elements[1:]
                fresh.snapshot_id = "settled"
                self.assertEqual(state.observe(Observation(after_step=first["step_id"], screen=fresh),None)["verdict"],"EXPECTED_MET")
            if snapshot == "dialog":
                self.assertEqual(reply["step"]["kind"], "WAIT")

    def test_numbered_session_choices_reject_replay(self):
        self.request.screen.elements[1].label = "Search"
        state = Session()
        first = state.turn(self.request,None)["step"]
        payload = {"step_id":first["step_id"], "snapshot_id":first["snapshot_id"], "selected_id":"n2"}
        self.assertIn("2. Search", first["caption"])
        self.assertIn("Which numbered highlight", first["say"])
        self.assertEqual(state.choice(payload)["step"]["target"], "n2")
        with self.assertRaises(ValueError):
            state.choice(payload)

    def test_speak_choice_names_in_displayed_order(self):
        self.request.screen.elements[0].label = "Display"
        self.request.screen.elements[1].label = "Storage"
        self.request.goal = "Display or Storage"
        for language in ("en-IN", "hi-IN", "ta-IN"):
            self.request.language = language
            step = plan(self.request).step
            self.assertEqual(step.choices, ["n1", "n2"])
            self.assertIn("2. Storage", step.caption)
            self.assertLess(step.say.index("Display"), step.say.index("Storage"))
            self.assertNotIn(" / ", step.say)
            if language == "en-IN":
                self.assertEqual(step.say, "Did you mean Display or Storage?")

    def test_privacy_and_empty_tree_during_recovery(self):
        provider = TestProvider()
        for private in (True, False):
            state = Session()
            first = state.turn(self.request,None)["step"]
            fresh = self.request.screen.model_copy(update={"snapshot_id":"new","sensitive":private,"elements":[]})
            state.request.mode = "ollama"
            reply = state.observe(Observation(after_step=first["step_id"],screen=fresh),provider)
            self.assertEqual(reply["detail"],"sensitive" if private else "unreadable")
        self.assertFalse(provider.calls)
