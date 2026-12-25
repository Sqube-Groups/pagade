"""Every language must have every line, the right placeholders, and only its own script."""
from pathlib import Path

folder = Path(__file__).resolve().parent.parent / "assets/lang"
SCRIPT = {"en": 0, "hi": 0x900, "mr": 0x900, "bn": 0x980, "pa": 0xA00, "gu": 0xA80, "or": 0xB00,
          "ta": 0xB80, "te": 0xC00, "kn": 0xC80, "ml": 0xD00}
keys = (folder / "keys.txt").read_text("utf-8").split()
for code, base in SCRIPT.items():
    lines = (folder / f"{code}.txt").read_text("utf-8").splitlines()
    assert len(lines) == len(keys), f"{code}: {len(lines)} lines, expected {len(keys)}"
    for key, line in zip(keys, lines):
        assert line.strip() == line and line, f"{code} {key}: empty or stray space"
        assert line.count("%s") == (key in ("winner", "developed_by", "contributor")), f"{code} {key}: placeholder"
        for ch in line:
            n = ord(ch)
            ok = n < 0x80 or ch in "×✕।\u200c\u200d" or (base and base <= n < base + 0x80)
            assert ok, f"{code} {key}: unexpected character {ch!r} in {line}"
print(f"PASS {len(SCRIPT)} languages, {len(keys)} lines each")
