#!/usr/bin/env python3
"""Validate all bundled RoozVazhe vocabulary JSON files."""
import json
import os
import re
import sys

REQUIRED_FILES = {
    "a1.json": ("A1", 100),
    "a2.json": ("A2", 100),
    "b1.json": ("B1", 100),
    "b2_part1.json": ("B2", 100),
    "b2_part2.json": ("B2", 100),
}
VALID_LEVELS = {"A1", "A2", "B1", "B2"}
VALID_CATEGORIES = {
    "daily", "family", "home", "food", "time", "education", "work", "travel",
    "nature", "health", "technology", "society", "emotion", "communication",
    "abstract", "hobby", "shopping", "weather"
}
PERSIAN_REGEX = re.compile(r"[\u0600-\u06FF]")


def validate(vocab_dir: str) -> int:
    errors = []
    seen_ids = set()
    seen_words = {}
    total_count = 0

    for filename, (expected_level, expected_count) in REQUIRED_FILES.items():
        path = os.path.join(vocab_dir, filename)
        if not os.path.isfile(path):
            errors.append(f"Missing required file: {path}")
            continue
        try:
            with open(path, encoding="utf-8") as fh:
                data = json.load(fh)
        except Exception as exc:
            errors.append(f"Invalid JSON in {filename}: {exc}")
            continue

        if not isinstance(data, list):
            errors.append(f"{filename}: root must be a JSON array")
            continue

        if len(data) != expected_count:
            errors.append(f"{filename}: expected {expected_count} entries, found {len(data)}")

        for idx, item in enumerate(data):
            total_count += 1
            if not isinstance(item, dict):
                errors.append(f"{filename}[{idx}]: entry must be an object")
                continue

            entry_id = str(item.get("id", "")).strip()
            word = str(item.get("word", "")).strip()
            meaning = str(item.get("meaning_fa", "")).strip()
            phonetic = str(item.get("phonetic", "")).strip()
            pos_fa = str(item.get("pos_fa", "")).strip()
            category = str(item.get("category", "")).strip()
            level = str(item.get("level", "")).strip().upper()
            examples = item.get("examples")

            if not entry_id:
                errors.append(f"{filename}[{idx}]: missing id")
            elif entry_id in seen_ids:
                errors.append(f"{filename}[{idx}]: duplicate id '{entry_id}'")
            else:
                seen_ids.add(entry_id)

            if not word:
                errors.append(f"{filename}[{idx}]: missing word")
            else:
                key = word.lower()
                if key in seen_words:
                    errors.append(
                        f"{filename}[{idx}]: duplicate word '{word}' (already in {seen_words[key]})"
                    )
                else:
                    seen_words[key] = filename

            if not meaning or not PERSIAN_REGEX.search(meaning):
                errors.append(f"{filename}[{idx}] ({word}): invalid or missing Persian meaning")

            if not phonetic or not (phonetic.startswith("/") and phonetic.endswith("/")):
                errors.append(f"{filename}[{idx}] ({word}): invalid IPA phonetic '{phonetic}'")

            if not pos_fa or not PERSIAN_REGEX.search(pos_fa):
                errors.append(f"{filename}[{idx}] ({word}): invalid Persian pos_fa '{pos_fa}'")

            if category not in VALID_CATEGORIES:
                errors.append(f"{filename}[{idx}] ({word}): invalid category '{category}'")

            if level not in VALID_LEVELS:
                errors.append(f"{filename}[{idx}] ({word}): invalid level '{level}'")
            elif level != expected_level:
                # Strict dataset consistency across level files
                errors.append(
                    f"{filename}[{idx}] ({word}): level '{level}' != expected '{expected_level}'"
                )

            if not isinstance(examples, list) or len(examples) != 2:
                errors.append(f"{filename}[{idx}] ({word}): must have exactly 2 examples")
            else:
                for e_idx, ex in enumerate(examples):
                    en = str(ex.get("en", "")).strip()
                    fa = str(ex.get("fa", "")).strip()
                    if not en or not fa or not PERSIAN_REGEX.search(fa):
                        errors.append(
                            f"{filename}[{idx}] ({word}): example {e_idx} missing valid en/fa text"
                        )

    if total_count < 500:
        errors.append(f"Total vocabulary count {total_count} < 500")

    print(f"Validated {total_count} entries ({len(seen_words)} unique words, {len(seen_ids)} unique IDs)")
    if errors:
        print(f"FAILED with {len(errors)} error(s):", file=sys.stderr)
        for err in errors[:50]:
            print(f"  - {err}", file=sys.stderr)
        return 1
    print("OK: All vocabulary checks passed.")
    return 0


if __name__ == "__main__":
    target = sys.argv[1] if len(sys.argv) > 1 else "app/src/main/assets/vocab"
    sys.exit(validate(target))
