#!/usr/bin/env python3
"""Genera un resumen Markdown del informe JSON de Trivy."""
from __future__ import annotations

import argparse
from collections import Counter
import copy
import html
import json
import os
from pathlib import Path
import sys
from typing import Any

SEVERITY_ORDER = ("CRITICAL", "HIGH", "MEDIUM", "LOW", "UNKNOWN")
SEVERITY_RANK = {severity: index for index, severity in enumerate(SEVERITY_ORDER)}
MAX_DISPLAYED_FINDINGS = 50
SAFE_SECRET_FIELDS = ("RuleID", "Category", "Severity", "StartLine", "EndLine")


def _markdown_cell(value: Any) -> str:
    if value is None or value == "":
        return "—"
    text = str(value).replace("\r", " ").replace("\n", " ")
    return html.escape(text, quote=False).replace("|", "&#124;")


def collect_findings(report: dict[str, Any]) -> list[dict[str, str]]:
    results = report.get("Results", [])
    if results is None:
        results = []
    if not isinstance(results, list):
        raise ValueError("El campo Results del informe Trivy debe ser una lista.")

    findings: list[dict[str, str]] = []
    for result in results:
        if not isinstance(result, dict):
            raise ValueError("Cada elemento de Results debe ser un objeto JSON.")

        vulnerabilities = result.get("Vulnerabilities")
        if vulnerabilities is None:
            vulnerabilities = []
        if not isinstance(vulnerabilities, list):
            raise ValueError("El campo Vulnerabilities debe ser una lista.")

        target = result.get("Target") or "—"
        for vulnerability in vulnerabilities:
            if not isinstance(vulnerability, dict):
                raise ValueError("Cada vulnerabilidad debe ser un objeto JSON.")

            severity = str(vulnerability.get("Severity") or "UNKNOWN").upper()
            if severity not in SEVERITY_RANK:
                severity = "UNKNOWN"

            findings.append(
                {
                    "severity": severity,
                    "id": str(vulnerability.get("VulnerabilityID") or "—"),
                    "package": str(vulnerability.get("PkgName") or "—"),
                    "installed": str(vulnerability.get("InstalledVersion") or "—"),
                    "fixed": str(vulnerability.get("FixedVersion") or "—"),
                    "target": str(target),
                }
            )

    findings.sort(
        key=lambda finding: (
            SEVERITY_RANK[finding["severity"]],
            finding["id"],
            finding["package"],
            finding["target"],
        )
    )
    return findings


def count_secret_detections(report: dict[str, Any]) -> int:
    results = report.get("Results", [])
    if results is None:
        return 0
    if not isinstance(results, list):
        raise ValueError("El campo Results del informe Trivy debe ser una lista.")

    count = 0
    for result in results:
        if not isinstance(result, dict):
            raise ValueError("Cada elemento de Results debe ser un objeto JSON.")
        secrets = result.get("Secrets")
        if secrets is None:
            continue
        if not isinstance(secrets, list):
            raise ValueError("El campo Secrets debe ser una lista.")
        if any(not isinstance(secret, dict) for secret in secrets):
            raise ValueError("Cada detección de secreto debe ser un objeto JSON.")
        count += len(secrets)
    return count


def sanitize_report(report: dict[str, Any]) -> dict[str, Any]:
    """Elimina del artefacto los valores y fragmentos asociados a secretos."""
    if not isinstance(report, dict):
        raise ValueError("La raíz del informe Trivy debe ser un objeto JSON.")

    # Valida Results y Secrets antes de recorrerlos en la copia.
    count_secret_detections(report)
    sanitized = copy.deepcopy(report)
    results = sanitized.get("Results")
    if not isinstance(results, list):
        return sanitized

    for result in results:
        secrets = result.get("Secrets")
        if isinstance(secrets, list):
            result["Secrets"] = [
                {field: secret[field] for field in SAFE_SECRET_FIELDS if field in secret}
                for secret in secrets
            ]

    return sanitized


def render_summary(
    report: dict[str, Any], max_findings: int = MAX_DISPLAYED_FINDINGS
) -> str:
    if not isinstance(report, dict):
        raise ValueError("La raíz del informe Trivy debe ser un objeto JSON.")
    if max_findings < 0:
        raise ValueError("max_findings no puede ser negativo.")

    findings = collect_findings(report)
    secret_count = count_secret_detections(report)
    counts = Counter(finding["severity"] for finding in findings)
    lines = ["## Resumen del escaneo Trivy", ""]

    artifact_name = report.get("ArtifactName")
    if artifact_name:
        lines.extend([f"**Imagen escaneada** {_markdown_cell(artifact_name)}", ""])

    lines.extend(["| Severidad | Hallazgos |", "| --- | ---: |"])
    for severity in SEVERITY_ORDER:
        lines.append(f"| {severity} | {counts.get(severity, 0)} |")
    lines.append(f"| Total | {len(findings)} |")
    lines.extend(["", "## Detecciones de secretos", "", f"**Total** {secret_count}", ""])
    if secret_count:
        lines.extend(["Los valores detectados no se muestran en este resumen.", ""])
    else:
        lines.extend(["El informe no contiene detecciones de secretos.", ""])

    if not findings:
        lines.extend(["El informe no contiene vulnerabilidades reportadas.", ""])
        return "\n".join(lines)

    lines.extend(
        [
            "## Detalle",
            "",
            "| Severidad | Identificador | Paquete | Instalada | Corregida | Objetivo |",
            "| --- | --- | --- | --- | --- | --- |",
        ]
    )

    displayed_findings = findings[:max_findings]
    for finding in displayed_findings:
        lines.append(
            "| "
            + " | ".join(
                _markdown_cell(finding[key])
                for key in ("severity", "id", "package", "installed", "fixed", "target")
            )
            + " |"
        )

    if len(findings) > len(displayed_findings):
        lines.extend(
            [
                "",
                f"Se muestran {len(displayed_findings)} de {len(findings)} hallazgos. "
                "El artefacto JSON conserva los detalles de vulnerabilidad y omite "
                "los valores detectados como secretos.",
            ]
        )

    lines.append("")
    return "\n".join(lines)


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("report", type=Path, help="ruta del informe JSON de Trivy")
    parser.add_argument(
        "--sanitized-report",
        type=Path,
        help="ruta donde escribir el informe JSON sin valores de secretos",
    )
    args = parser.parse_args(argv)

    try:
        with args.report.open(encoding="utf-8") as report_file:
            report = json.load(report_file)
        summary = render_summary(report)

        if args.sanitized_report:
            sanitized = sanitize_report(report)
            args.sanitized_report.write_text(
                json.dumps(sanitized, ensure_ascii=False, indent=2) + "\n",
                encoding="utf-8",
            )

        summary_path = os.environ.get("GITHUB_STEP_SUMMARY")
        if summary_path:
            with open(summary_path, "a", encoding="utf-8") as summary_file:
                summary_file.write(summary)
        else:
            sys.stdout.write(summary)
    except (OSError, json.JSONDecodeError, ValueError) as error:
        print(f"No se pudo generar el resumen Trivy: {error}", file=sys.stderr)
        return 2

    return 0


if __name__ == "__main__":
    raise SystemExit(main())
