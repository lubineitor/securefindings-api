#!/usr/bin/env python3
"""Comprueba la estructura esencial del SBOM CycloneDX generado por Maven."""
from __future__ import annotations

import argparse
import json
from pathlib import Path
import sys
from typing import Any


def validate_sbom(sbom: Any) -> int:
    """Valida los campos esenciales y devuelve el número de componentes."""
    if not isinstance(sbom, dict):
        raise ValueError("La raíz del SBOM debe ser un objeto JSON.")

    if sbom.get("bomFormat") != "CycloneDX":
        raise ValueError("El campo bomFormat debe ser 'CycloneDX'.")

    spec_version = sbom.get("specVersion")
    if not isinstance(spec_version, str) or not spec_version.strip():
        raise ValueError("El campo specVersion debe ser una cadena no vacía.")

    bom_version = sbom.get("version")
    if bom_version is not None and (
        not isinstance(bom_version, int)
        or isinstance(bom_version, bool)
        or bom_version < 1
    ):
        raise ValueError("El campo version debe ser un entero positivo si está presente.")

    components = sbom.get("components")
    if not isinstance(components, list) or not components:
        raise ValueError("El SBOM debe contener una lista de componentes no vacía.")

    component_refs: set[str] = set()
    for index, component in enumerate(components):
        if not isinstance(component, dict):
            raise ValueError(f"El componente {index} debe ser un objeto JSON.")

        for field in ("name", "type"):
            value = component.get(field)
            if not isinstance(value, str) or not value.strip():
                raise ValueError(
                    f"El campo {field} del componente {index} debe ser una cadena no vacía."
                )

        bom_ref = component.get("bom-ref")
        if bom_ref is None:
            continue
        if not isinstance(bom_ref, str) or not bom_ref.strip():
            raise ValueError(f"El bom-ref del componente {index} debe ser una cadena no vacía.")
        if bom_ref in component_refs:
            raise ValueError(f"El bom-ref '{bom_ref}' está repetido entre los componentes.")
        component_refs.add(bom_ref)

    return len(components)


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("sbom", type=Path, help="ruta del SBOM CycloneDX en formato JSON")
    args = parser.parse_args(argv)

    try:
        with args.sbom.open(encoding="utf-8") as sbom_file:
            sbom = json.load(sbom_file)
        component_count = validate_sbom(sbom)
    except (OSError, json.JSONDecodeError, ValueError) as error:
        print(f"No se pudo validar el SBOM CycloneDX: {error}", file=sys.stderr)
        return 2

    print(
        f"SBOM CycloneDX validado: {component_count} componentes, "
        f"especificación {sbom['specVersion']}."
    )
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
