#!/usr/bin/env python3
"""
Генерация каркаса гибридного подхода по YAML-спецификации.
Создаёт stub Java-файлы по списку expectedArtifacts.
"""
from __future__ import annotations

import argparse
import json
import sys
from pathlib import Path

try:
    import yaml
except ImportError:
    print("Установите PyYAML: pip install pyyaml", file=sys.stderr)
    sys.exit(1)

PACKAGE = "com.experiment.requestapproval"


def load_spec(path: Path) -> dict:
    with path.open(encoding="utf-8") as f:
        return yaml.safe_load(f)


def java_stub(class_name: str, layer_pkg: str) -> str:
    return f"""package {PACKAGE}.{layer_pkg};

/**
 * Stub generated from hybrid scaffold — replace with implementation.
 */
public class {class_name} {{
}}
"""


def test_stub(class_name: str) -> str:
    return f"""package {PACKAGE};

/**
 * Test stub — замените содержимым из эталонного request-approval-experiment.
 */
public class {class_name} {{
}}
"""


def main() -> None:
    ap = argparse.ArgumentParser(description="Hybrid scaffold from request-approval YAML")
    ap.add_argument("--spec", type=Path, default=None)
    ap.add_argument("--out", type=Path, required=True)
    args = ap.parse_args()

    exp_root = Path(__file__).resolve().parent.parent
    spec_path = args.spec or (exp_root / "spec" / "request-approval.yaml")
    spec = load_spec(spec_path)
    out: Path = args.out

    src_main_root = out / "src" / "main" / "java" / "com" / "experiment" / "requestapproval"
    src_test_root = out / "src" / "test" / "java" / "com" / "experiment" / "requestapproval"

    artifacts: dict = spec.get("expectedArtifacts") or {}
    manifest = {
        "module": spec.get("module"),
        "generatedFiles": [],
        "transitions": spec.get("transitions"),
        "businessRules": spec.get("businessRules"),
    }

    # layer -> (relative subpackage under requestapproval, use test root?)
    layout = {
        "controller": ("controller", False),
        "dto": ("dto", False),
        "application": ("application", False),
        "domain": ("domain", False),
        "workflow": ("workflow", False),
        "policy": ("policy", False),
        "repository": ("repository", False),
        "audit": ("audit", False),
        "tests": ("", True),
    }

    for layer, (subpkg, is_test) in layout.items():
        files = artifacts.get(layer) or []
        if is_test:
            base = src_test_root
            for fname in files:
                if not str(fname).endswith(".java"):
                    continue
                class_name = str(fname).replace(".java", "")
                path = base / fname
                path.parent.mkdir(parents=True, exist_ok=True)
                if not path.exists():
                    path.write_text(test_stub(class_name), encoding="utf-8")
                manifest["generatedFiles"].append(str(path.relative_to(out)))
        else:
            base = src_main_root / subpkg if subpkg else src_main_root
            base.mkdir(parents=True, exist_ok=True)
            for fname in files:
                if not str(fname).endswith(".java"):
                    continue
                class_name = str(fname).replace(".java", "")
                path = base / fname
                if not path.exists():
                    path.write_text(java_stub(class_name, subpkg), encoding="utf-8")
                manifest["generatedFiles"].append(str(path.relative_to(out)))

    (out / "scaffold-manifest.json").write_text(
        json.dumps(manifest, ensure_ascii=False, indent=2), encoding="utf-8"
    )
    (out / "SCAFFOLD_README.txt").write_text(
        "Каркас из experiment/spec/request-approval.yaml. "
        "Реализуйте классы и скопируйте pom.xml + ресурсы из эталона request-approval-experiment.\n",
        encoding="utf-8",
    )
    print(f"Scaffold written to {out}")


if __name__ == "__main__":
    main()
