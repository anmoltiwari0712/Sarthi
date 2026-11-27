import json
import unittest
from unittest.mock import patch

from jsonschema import Draft202012Validator, ValidationError

from server.main import ROOT, example_turn, health, status


class FoundationTests(unittest.TestCase):
    def test_examples_match_schemas(self):
        for name in ("turn", "session"):
            schema = json.loads((ROOT / f"protocol/schemas/{name}.v1.json").read_text())
            example = json.loads((ROOT / f"protocol/examples/{name}.json").read_text())
            Draft202012Validator.check_schema(schema)
            Draft202012Validator(schema).validate(example)

    def test_malformed_turn_rejected(self):
        schema = json.loads((ROOT / "protocol/schemas/turn.v1.json").read_text())
        turn = example_turn()
        del turn["step"]["kind"]
        with self.assertRaises(ValidationError):
            Draft202012Validator(schema).validate(turn)

    def test_example_references(self):
        turn = example_turn()
        step = turn["step"]
        self.assertEqual(step["snapshot_id"], turn["screen"]["snapshot_id"])
        self.assertIn(step["target"], {e["id"] for e in turn["screen"]["elements"]})
        self.assertEqual(step["step_id"], turn["observation"]["after_step"])
        expect = step["expect"]
        self.assertEqual(turn["observation"]["screen"][expect["predicate"]], expect["value"])

    def test_readiness(self):
        self.assertEqual(health()["status"], "ok")
        for key, expected in [("", "key_not_set"), ("your-api-key-here", "key_not_set"), ("example-credential", "adapter_pending")]:
            with patch.dict("os.environ", {"SARTHI_LLM_API_KEY": key, "SARTHI_OLLAMA_MODEL": ""}):
                self.assertEqual(status()["planner"], expected)
                self.assertFalse(status()["live_guidance"])
                self.assertNotIn(key, status().values())
