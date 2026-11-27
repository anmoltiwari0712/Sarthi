"""Version-one transport types. Existing foundation fixtures remain valid."""
from typing import Annotated, Literal
from pydantic import BaseModel, ConfigDict, Field, model_validator

Id = Annotated[str, Field(min_length=1, max_length=128)]
Text = Annotated[str, Field(min_length=1, max_length=500)]
Mode = Literal["keyless", "ollama"]
Language = Literal["en-IN", "hi-IN", "ta-IN"]
Kind = Literal["GUIDE_TAP", "GUIDE_TYPE", "GUIDE_SCROLL", "GUIDE_LONG_PRESS", "GUIDE_BACK",
               "GUIDE_HOME", "ASK_CHOICE", "ASK_CLARIFY", "CHECK_SUCCESS", "CANNOT_HELP", "WAIT"]


class Wire(BaseModel):
    model_config = ConfigDict(extra="forbid", populate_by_name=True, str_strip_whitespace=True)


class Element(Wire):
    id: Id
    label: Annotated[str, Field(max_length=500)]
    role: Id
    bounds: tuple[int, int, int, int]
    clickable: bool
    editable: bool
    scrollable: bool
    long_clickable: bool = False
    enabled: bool = True
    focused: bool = False
    password: bool = False
    parent: Id | None = None


class Screen(Wire):
    version: Literal["sarthi.screen/v1"] = Field(alias="schema")
    snapshot_id: Id
    package: Id
    ime_visible: bool
    elements: list[Element] = Field(max_length=700)
    sensitive: bool = False
    hidden: bool = False
    dialog: bool = False
    screen_px: tuple[int, int] | None = None

    @model_validator(mode="after")
    def unique_ids(self):
        if len({e.id for e in self.elements}) != len(self.elements):
            raise ValueError("Duplicate element identifiers")
        return self


class Expect(Wire):
    predicate: Literal["ime_visible", "screen_changed", "editable_focused", "package_changed"]
    value: bool = True


class Suggestion(Wire):
    kind: Kind
    target: Id | None = None
    choices: list[Id] = Field(default_factory=list, max_length=3)
    expect: Expect | None = None


class Step(Suggestion):
    version: Literal["sarthi.step/v1"] = Field("sarthi.step/v1", alias="schema")
    step_id: Id
    snapshot_id: Id
    caption: Text
    say: Text


class History(Wire):
    kind: Kind
    label: str = Field(max_length=100)
    verdict: Literal["EXPECTED_MET", "TAPPED_TARGET_PENDING", "UNEXPECTED_SAME_APP", "LEFT_APP",
                     "INTERRUPTION", "NO_CHANGE", "STALE_STEP", "SCREEN_BLOCKED"]


class Plan(Wire):
    goal: Text
    screen: Screen
    language: Language = "en-IN"
    mode: Mode = "keyless"
    history: list[History] = Field(default_factory=list, max_length=8)


class Action(Wire):
    type: Literal["click", "scroll", "type", "long_press", "back", "home"]
    element_id: Id | None = None


class Observation(Wire):
    version: Literal["sarthi.observation/v1"] = Field("sarthi.observation/v1", alias="schema")
    after_step: Id
    user_action: Action | None = None
    screen: Screen


class Choice(Wire):
    goal: Text
    language: Language = "en-IN"
    screen: Screen
    step: Step
    selected_id: Id


class Verify(Wire):
    before: Screen
    step: Step
    observation: Observation


class Decision(Wire):
    step: Step
    provider: Literal["keyless", "ollama", "policy", "test", "user"]
    detail: str
    latency_ms: int
    attempts: int = 0
