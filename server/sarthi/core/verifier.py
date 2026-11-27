from server.sarthi.contracts import Verify
from .screen import fingerprint, sensitive


def verify(turn: Verify) -> str:
    old, step, obs = turn.before, turn.step, turn.observation
    fresh, action = obs.screen, obs.user_action
    if step.snapshot_id != old.snapshot_id or obs.after_step != step.step_id:
        return "STALE_STEP"
    if sensitive(fresh) or fresh.hidden:
        return "SCREEN_BLOCKED"
    if old.snapshot_id == fresh.snapshot_id and fingerprint(old) != fingerprint(fresh):
        return "STALE_STEP"
    if step.target and not any(e.id == step.target for e in old.elements):
        return "STALE_STEP"
    exp = step.expect
    if old.package != fresh.package and not (exp and exp.predicate == "package_changed" and exp.value):
        return "LEFT_APP"
    if fresh.dialog:
        return "INTERRUPTION"
    if action and step.target and action.element_id is not None and action.element_id != step.target:
        return "UNEXPECTED_SAME_APP"
    gesture = {"GUIDE_TAP": "click", "GUIDE_TYPE": "type", "GUIDE_SCROLL": "scroll",
               "GUIDE_LONG_PRESS": "long_press", "GUIDE_BACK": "back", "GUIDE_HOME": "home"}
    if action and gesture.get(step.kind) != action.type:
        return "UNEXPECTED_SAME_APP"
    changed = fingerprint(old) != fingerprint(fresh)
    if exp and exp.predicate == "screen_changed" and step.target and changed:
        if not action or action.element_id != step.target:
            return "UNEXPECTED_SAME_APP"
    if exp:
        focus = lambda screen: any(e.editable and e.focused for e in screen.elements)
        previous, current = {"screen_changed": (False, changed),
                             "ime_visible": (old.ime_visible, fresh.ime_visible),
                             "package_changed": (False, old.package != fresh.package),
                             "editable_focused": (focus(old), focus(fresh))}[exp.predicate]
        if previous != current and current == exp.value:
            return "EXPECTED_MET"
    if action and action.element_id and action.element_id == step.target and not changed:
        return "TAPPED_TARGET_PENDING"
    return "UNEXPECTED_SAME_APP" if changed or action else "NO_CHANGE"
