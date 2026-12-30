"""Writes app/src/test/resources/chat_format_fixtures.json from llama.cpp's own chat code.

Build the renderer first (from the repository root):
    g++ -std=c++17 -I app/src/main/cpp/llama.cpp/include -I app/src/main/cpp/llama.cpp/src \
        -I app/src/main/cpp/llama.cpp/ggml/include tools/chat-format-fixtures/chatref.cpp \
        app/src/main/cpp/llama.cpp/src/llama-chat.cpp -o build/chatref
then run: python3 tools/chat-format-fixtures/make_fixtures.py build/chatref
"""
import json
import os
import subprocess
import sys
import tempfile

FORMATS = {"CHATML": "chatml", "LLAMA3": "llama3", "GEMMA": "gemma", "PHI3": "phi3", "PHI4": "phi4", "DEEPSEEK": "deepseek3"}

TOOLS = (
    "# Tools\n\nYou may call one or more functions to assist with the user query.\n\n<tools>\n"
    '{"type": "function", "function": {"name": "set_alarm", "parameters": {"type": "object"}}}\n</tools>\n\n'
    "For each function call, return a json object with function name and arguments within <tool_call></tool_call> XML tags:\n"
    "<tool_call>\n{\"name\": <function-name>, \"arguments\": <args-json-object>}\n</tool_call>"
)

CASES = [
    ("plain", [("system", "You are Aura.\nBe brief."), ("user", "Hello 👋 naïve café?")], True),
    ("no_system", [("user", "What is 2 + 2?")], True),
    (
        "tool_round_trip",
        [
            ("system", "You are Aura.\n\n" + TOOLS),
            ("user", "Wake me at 6:45"),
            ("assistant", '<tool_call>\n{"name": "set_alarm", "arguments": {"hour": 6, "minute": 45}}\n</tool_call>'),
            ("user", '<tool_response>\n{"ok": true}\n</tool_response>\n<tool_response>\n{"ok": false}\n</tool_response>'),
        ],
        True,
    ),
    (
        "multi_turn_whitespace",
        [
            ("system", "  Spaced system prompt.\n"),
            ("user", "\n  First question\t\n"),
            ("assistant", " First answer at 6:45\u202fam. "),
            ("user", "Second — question?\u202f"),
            ("assistant", "Second answer\n\n"),
            ("user", "Third"),
        ],
        True,
    ),
    ("ends_with_assistant", [("system", "S"), ("user", "Q"), ("assistant", "A")], False),
    ("warm_up_prefix", [("system", "You are Aura.\n\n" + TOOLS)], False),
    ("second_system_turn", [("system", "First."), ("user", "Q1"), ("assistant", "A1"), ("system", "Later note."), ("user", "Q2")], True),
]


def render(binary, name, turns, generation):
    with tempfile.TemporaryDirectory() as tmp:
        tmpl = os.path.join(tmp, "template")
        data = os.path.join(tmp, "turns")
        with open(tmpl, "w", encoding="utf-8") as f:
            f.write(name)
        with open(data, "w", encoding="utf-8", newline="") as f:
            for role, content in turns:
                f.write(role + "\x1f" + content + "\x1e")
        out = subprocess.run([binary, tmpl, data, "1" if generation else "0"], capture_output=True, check=True)
        return out.stdout.decode("utf-8")


def main():
    binary = sys.argv[1]
    fixtures = []
    for fmt, name in FORMATS.items():
        for case, turns, generation in CASES:
            fixtures.append({
                "name": f"{fmt.lower()}_{case}",
                "format": fmt,
                "turns": [{"role": r, "content": c} for r, c in turns],
                "generation": generation,
                "expected": render(binary, name, turns, generation),
            })
    root = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
    path = os.path.join(root, "app", "src", "test", "resources", "chat_format_fixtures.json")
    with open(path, "w", encoding="utf-8") as f:
        json.dump(fixtures, f, ensure_ascii=False, indent=1)
        f.write("\n")
    print(len(fixtures), "fixtures")


if __name__ == "__main__":
    main()
