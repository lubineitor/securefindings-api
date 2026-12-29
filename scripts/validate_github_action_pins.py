#!/usr/bin/env python3
"""Comprueba que las acciones de los workflows usen referencias inmutables."""
from __future__ import annotations

import argparse
import re
from pathlib import Path
import sys

USES_PATTERN = re.compile(r"""^\s*(?:-\s*)?uses:\s*["']?([^"'\s#]+)""")
COMMIT_SHA_PATTERN = re.compile(r"^[0-9a-fA-F]{40}$")
DOCKER_DIGEST_PATTERN = re.compile(r"^docker://.+@sha256:[0-9a-fA-F]{64}$")


def is_pinned_reference(reference: str) -> bool:
    """Indica si una acción local, un commit SHA o una imagen por digest es inmutable."""
    if reference.startswith("./"):
        return True

    if reference.startswith("docker://"):
        return DOCKER_DIGEST_PATTERN.fullmatch(reference) is not None

    _, separator, revision = reference.rpartition("@")
    return bool(separator and COMMIT_SHA_PATTERN.fullmatch(revision))


def find_unpinned_actions(workflow_path: Path) -> list[str]:
    """Devuelve las referencias mutables encontradas en un workflow."""
    violations: list[str] = []
    for line_number, line in enumerate(
        workflow_path.read_text(encoding="utf-8").splitlines(), start=1
    ):
        match = USES_PATTERN.match(line)
        if match is None:
            continue

        reference = match.group(1)
        if not is_pinned_reference(reference):
            violations.append(f"{workflow_path}:{line_number}: {reference}")

    return violations


def find_workflow_violations(workflows_directory: Path) -> list[str]:
    """Valida todos los archivos YAML de workflows de forma recursiva."""
    if not workflows_directory.is_dir():
        raise ValueError(f"No existe el directorio de workflows: {workflows_directory}")

    workflow_files = sorted(
        path
        for path in workflows_directory.rglob("*")
        if path.is_file() and path.suffix.lower() in {".yaml", ".yml"}
    )
    if not workflow_files:
        raise ValueError(
            f"No se encontraron archivos YAML en {workflows_directory}."
        )

    return [
        violation
        for workflow_path in workflow_files
        for violation in find_unpinned_actions(workflow_path)
    ]


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument(
        "workflows_directory",
        type=Path,
        help="directorio de workflows que se va a comprobar",
    )
    args = parser.parse_args(argv)

    try:
        violations = find_workflow_violations(args.workflows_directory)
    except (OSError, ValueError) as error:
        print(f"No se pudieron validar las acciones de GitHub: {error}", file=sys.stderr)
        return 2

    if violations:
        print(
            "Se encontraron acciones sin una referencia inmutable:",
            file=sys.stderr,
        )
        for violation in violations:
            print(f"- {violation}", file=sys.stderr)
        return 1

    print("Todas las acciones de los workflows usan referencias inmutables.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
