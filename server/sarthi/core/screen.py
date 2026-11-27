"""Minimise input before it can reach a provider or session history."""
import re
import unicodedata
from server.sarthi.contracts import Screen

SENSITIVE = re.compile(r"password|passcode|one.time (?:code|password)|\botp\b|\bpin\b|cvv|credit card|\bbank(?:ing)?\b|payment|send money|transfer money|\bupi\b|पासवर्ड|ओटीपी|भुगतान|पैसे भेज|கடவுச்சொல்|பணம் அனுப்", re.I)
IDENTIFIER = re.compile(r"\S+@\S+|https?://\S+|\+?\d[\d() .-]{3,}\d|\d{4,}")
UNSAFE_ACTION = re.compile(r"factory reset|erase (?:all|everything)|delete (?:my |all )?(?:account|data)|install (?:an )?unknown", re.I)


def clean(text: str) -> str:
    value = unicodedata.normalize("NFKC", text)
    return IDENTIFIER.sub("[hidden]", " ".join(value.split()))[:500]


def sensitive(screen: Screen, goal: str = "") -> bool:
    return (screen.sensitive or bool(SENSITIVE.search(goal + " " + screen.package.replace(".", " ")))
            or any(e.password or SENSITIVE.search(e.label + " " + e.role) for e in screen.elements))


def controls(screen: Screen):
    # Only an unlabeled actionable container inherits a descendant's display label.
    by_id = {e.id: e for e in screen.elements}
    inherited = {}
    for child in screen.elements:
        if child.editable or not child.label or not child.enabled:
            continue
        parent = child.parent
        for _ in range(3):
            ancestor = by_id.get(parent)
            if not ancestor:
                break
            if ancestor.clickable and not ancestor.label:
                inherited.setdefault(ancestor.id, []).append(clean(child.label))
                break
            parent = ancestor.parent
    result = []
    for e in screen.elements:
        x, y, right, bottom = e.bounds
        if not e.enabled or right <= max(0, x) or bottom <= max(0, y):
            continue
        if screen.screen_px and (x >= screen.screen_px[0] or y >= screen.screen_px[1]):
            continue
        if not (e.clickable or e.editable or e.scrollable or e.long_clickable):
            continue
        label = "Text field" if e.editable else clean(e.label or " ".join(inherited.get(e.id, [])))[:80]
        if label and label != "[hidden]":
            result.append(e.model_copy(update={"label": label}))
    return sorted(result, key=lambda e: (e.bounds[1], e.bounds[0]))[:150]


def fingerprint(screen: Screen):
    # IDs can be regenerated when Android resamples an unchanged screen.
    return (screen.package, screen.ime_visible, screen.dialog,
            tuple((e.label, e.role, e.bounds, e.focused, e.enabled) for e in controls(screen)))
