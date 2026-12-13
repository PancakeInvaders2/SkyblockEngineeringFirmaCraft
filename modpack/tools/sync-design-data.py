#!/usr/bin/env python3
"""Sync KubeJS runtime dumps into the design-tools importer inputs."""

import argparse
import json
import os
from pathlib import Path


ROOT = Path(__file__).resolve().parents[2]
DEFAULT_INSTANCE = Path(
    os.environ.get(
        "PACKWIZ_INSTANCE_DIR",
        "/mnt/LinuxSSD/Games/Minecraft/instances/1.21.1_dev_packwiz/minecraft",
    )
)
SOURCE_ROOT = Path("kubejs") / "debug"
TARGET_ROOT = (
    ROOT / "design" / "tools" / "src" / "main" / "resources" / "extracted_json_data"
)
DATA_TREES = ("loot_tables", "recipes", "tags/item", "tags/fluid")


def load_tree(source: Path) -> dict[Path, bytes]:
    if not source.is_dir():
        raise FileNotFoundError(f"Required KubeJS dump directory not found: {source}")

    files = {}
    for path in source.rglob("*.json"):
        relative = path.relative_to(source)
        try:
            json.loads(path.read_text(encoding="utf-8"))
        except (OSError, UnicodeDecodeError, json.JSONDecodeError) as error:
            raise ValueError(f"Invalid JSON dump {path}: {error}") from error
        files[relative] = path.read_bytes()

    if not files:
        raise ValueError(f"No JSON dumps found under {source}")
    return files


def plan_tree(source: Path, target: Path) -> tuple[
    dict[Path, bytes],
    dict[Path, Path],
    set[Path],
    int,
    int,
]:
    source_files = load_tree(source)
    target_files = {
        path.relative_to(target): path
        for path in target.rglob("*.json")
    } if target.is_dir() else {}

    added = 0
    updated = 0
    for relative, content in source_files.items():
        existing = target_files.get(relative)
        if existing is None:
            added += 1
        elif existing.read_bytes() != content:
            updated += 1

    stale = set(target_files) - set(source_files)
    return source_files, target_files, stale, added, updated


def apply_tree(
    source_files: dict[Path, bytes],
    target: Path,
    target_files: dict[Path, Path],
    stale: set[Path],
) -> None:
    for relative, content in source_files.items():
        destination = target / relative
        destination.parent.mkdir(parents=True, exist_ok=True)
        if not destination.exists() or destination.read_bytes() != content:
            destination.write_bytes(content)
    for relative in stale:
        target_files[relative].unlink()


def main() -> None:
    parser = argparse.ArgumentParser(
        description=(
            "Validate and sync generated KubeJS dumps into design-tools inputs. "
            "Defaults to a dry run; pass --apply to modify tracked files."
        )
    )
    parser.add_argument(
        "--instance",
        type=Path,
        default=DEFAULT_INSTANCE,
        help="Minecraft instance directory containing kubejs/debug",
    )
    parser.add_argument(
        "--apply",
        action="store_true",
        help="Copy generated dumps and remove stale JSON files from importer inputs",
    )
    args = parser.parse_args()

    source_root = args.instance / SOURCE_ROOT
    plans = []
    grand_totals = [0, 0, 0]
    for tree in DATA_TREES:
        plan = plan_tree(
            source_root / tree,
            TARGET_ROOT / tree,
        )
        source_files, target_files, stale, added, updated = plan
        deleted = len(stale)
        plans.append((tree, plan))
        grand_totals = [
            total + current
            for total, current in zip(grand_totals, (added, updated, deleted))
        ]
        print(f"{tree}: {added} added, {updated} updated, {deleted} removed")

    if args.apply:
        for tree, plan in plans:
            source_files, target_files, stale, _, _ = plan
            apply_tree(
                source_files,
                TARGET_ROOT / tree,
                target_files,
                stale,
            )

    action = "Synced" if args.apply else "Dry run"
    print(
        f"{action}: {grand_totals[0]} added, {grand_totals[1]} updated, "
        f"{grand_totals[2]} removed."
    )
    if not args.apply:
        print("No files changed. Re-run with --apply to update the importer inputs.")


if __name__ == "__main__":
    main()
