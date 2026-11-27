"""Reason one turn at a time using only the current snapshot and observed history."""
import unicodedata
import time
from uuid import uuid4
from server.sarthi.localization import instruction, spoken_instruction
from server.sarthi.contracts import Choice, Decision, Expect, Plan, Step, Suggestion
from .screen import UNSAFE_ACTION, clean, controls, sensitive

CAPABILITIES = {"GUIDE_TAP": "clickable", "GUIDE_TYPE": "editable", "GUIDE_SCROLL": "scrollable",
                "GUIDE_LONG_PRESS": "long_clickable"}
STOP_WORDS = set("a an and can could do for help how i in is me my of on open please show tap the to want where with".split())


def tokens(text):
    words = "".join(c if unicodedata.category(c)[0] in "LNM" else " " for c in text.casefold())
    return set(words.split()) - STOP_WORDS


def match(goal, elements):
    words = tokens(goal)
    scores = []
    for e in elements:
        label = tokens(e.label)
        shared = label & words
        if shared:
            scores.append((len(shared) / max(1, len(label)), len(shared), e))
    if not scores:
        return Suggestion(kind="ASK_CLARIFY")
    best = max((ratio, count) for ratio, count, _ in scores)
    winners = [e for ratio, count, e in scores if (ratio, count) == best]
    if len(winners) > 1:
        return Suggestion(kind="ASK_CHOICE", choices=[e.id for e in winners[:3]])
    e = winners[0]
    kind = next(k for k, flag in CAPABILITIES.items() if getattr(e, flag))
    return Suggestion(kind=kind, target=e.id, expect=Expect(predicate="screen_changed"))


def validate(proposal, elements):
    by_id = {e.id: e for e in elements}
    if proposal.kind in CAPABILITIES:
        e = by_id.get(proposal.target)
        if not e or not getattr(e, CAPABILITIES[proposal.kind]):
            raise ValueError("Target is absent or incompatible with action")
        if proposal.expect is None:
            raise ValueError("Missing observable expectation")
    elif proposal.target is not None:
        raise ValueError("Unexpected target")
    if proposal.kind == "ASK_CHOICE":
        choices = set(proposal.choices)
        if len(choices) != len(proposal.choices) or len(choices) < 2 or not choices <= by_id.keys():
            raise ValueError("Choices must be distinct visible controls")
    elif proposal.choices:
        raise ValueError("Unexpected choices")
    return proposal


def plan(request: Plan, provider=None, *, recovery=None) -> Decision:
    start = time.monotonic()
    source, detail, attempts = "policy", "", 0
    elements = []
    if sensitive(request.screen, request.goal) or UNSAFE_ACTION.search(request.goal):
        proposal, detail = Suggestion(kind="CANNOT_HELP"), "sensitive"
    elif request.screen.hidden or not (elements := controls(request.screen)):
        proposal, detail = Suggestion(kind="CANNOT_HELP"), "unreadable"
    elif request.screen.dialog:
        proposal, detail = Suggestion(kind="WAIT"), "dialog"
    elif recovery in ("LEFT_APP", "UNEXPECTED_SAME_APP"):
        predicate = "package_changed" if recovery == "LEFT_APP" else "screen_changed"
        proposal = Suggestion(kind="GUIDE_BACK", expect=Expect(predicate=predicate))
        detail = "wrong_app" if recovery == "LEFT_APP" else "wrong_page"
    elif recovery == "return_app":
        proposal, detail = Suggestion(kind="WAIT"), "return_app"
    elif recovery == "unresolved":
        proposal, detail = Suggestion(kind="ASK_CLARIFY"), "repeated_failure"
    else:
        goal = clean(request.goal)
        # A provider sees only bounded, redacted action history.
        history = [{"kind": h.kind, "label": clean(h.label), "verdict": h.verdict} for h in request.history
                   if not sensitive(request.screen.model_copy(update={"elements": []}), h.label)]
        if request.mode == "ollama" and provider is not None:
            hint = ""
            for attempts in (1, 2):
                try:
                    proposal = validate(Suggestion.model_validate(provider.suggest(goal, elements, history, hint, request.language)), elements)
                    source, detail = provider.name, "validated"
                    break
                except ValueError:
                    hint = "The last selection was invalid. Use an available control and a compatible action."
                except (OSError, TimeoutError):
                    break
        if source == "policy":
            proposal = validate(match(goal, elements), elements)
            source = "keyless"
            detail = "label_match" if request.mode == "keyless" else "provider_fallback"
        if proposal.target:
            label = next(e.label for e in elements if e.id == proposal.target)
            if len(history) >= 2 and all(h["label"] == label and h["verdict"] in ("LEFT_APP", "UNEXPECTED_SAME_APP")
                                         for h in history[-2:]):
                proposal, detail = Suggestion(kind="ASK_CLARIFY"), "repeated_failure"
            else:
                duplicates = [e.id for e in elements if e.label.casefold() == label.casefold()
                              and getattr(e, CAPABILITIES[proposal.kind])]
                if len(duplicates) > 1:
                    proposal = Suggestion(kind="ASK_CHOICE", choices=duplicates[:3])
                    detail = "ambiguous_label"
        literal = match(goal, elements)
        if proposal.kind == "ASK_CLARIFY" and detail != "repeated_failure" and literal.target:
            candidate = next(e for e in elements if e.id == literal.target)
            if tokens(candidate.label) and tokens(candidate.label) <= tokens(goal):
                proposal, source, detail = literal, "keyless", "explicit_label"
        if literal.kind == "ASK_CHOICE" and detail != "repeated_failure" and (proposal.kind == "ASK_CLARIFY" or
                proposal.kind in CAPABILITIES and proposal.target in literal.choices):
            proposal, detail = literal, "ambiguous_label"
    caption = instruction(proposal, elements, request.language, detail)
    step = Step(**proposal.model_dump(), step_id=uuid4().hex, snapshot_id=request.screen.snapshot_id,
                caption=caption, say=spoken_instruction(proposal, elements, request.language, caption))
    return Decision(step=step, provider=source, detail=detail, attempts=attempts,
                    latency_ms=round((time.monotonic() - start) * 1000))

def choose(request: Choice) -> Decision:
    if request.step.snapshot_id != request.screen.snapshot_id or request.step.kind != "ASK_CHOICE":
        raise ValueError("Choice belongs to another step")
    if sensitive(request.screen, request.goal) or request.screen.hidden or UNSAFE_ACTION.search(request.goal):
        return plan(Plan(goal=request.goal, screen=request.screen, language=request.language))
    elements = controls(request.screen)
    validate(request.step, elements)
    if request.selected_id not in request.step.choices:
        raise ValueError("Choose one of the offered controls")
    element = next(e for e in elements if e.id == request.selected_id)
    action = next(k for k, flag in CAPABILITIES.items() if getattr(element, flag))
    proposal = Suggestion(kind=action, target=element.id, expect=Expect(predicate="screen_changed"))
    caption = instruction(proposal, elements, request.language, "")
    step = Step(**proposal.model_dump(), step_id=uuid4().hex, snapshot_id=request.screen.snapshot_id,
                caption=caption, say=spoken_instruction(proposal, elements, request.language, caption))
    return Decision(step=step, provider="user", detail="user_choice", latency_ms=0)
