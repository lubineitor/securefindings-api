import json
import sys
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))

import summarize_trivy_report


class TrivySummaryTest(unittest.TestCase):
    def test_resume_conteos_y_detalles_ordenados_por_severidad(self):
        report = {
            "ArtifactName": "securefindings-api:ci",
            "Results": [
                {
                    "Target": "application.jar",
                    "Vulnerabilities": [
                        {
                            "VulnerabilityID": "CVE-2025-0002",
                            "PkgName": "spring-core",
                            "InstalledVersion": "1.0.0",
                            "FixedVersion": "1.0.1",
                            "Severity": "HIGH",
                        },
                        {
                            "VulnerabilityID": "CVE-2025-0001",
                            "PkgName": "libc",
                            "InstalledVersion": "2.0.0",
                            "FixedVersion": "",
                            "Severity": "CRITICAL",
                        },
                    ],
                }
            ],
        }

        summary = summarize_trivy_report.render_summary(report)

        self.assertIn("| CRITICAL | 1 |", summary)
        self.assertIn("| HIGH | 1 |", summary)
        self.assertIn("| Total | 2 |", summary)
        self.assertLess(summary.index("CVE-2025-0001"), summary.index("CVE-2025-0002"))
        self.assertIn("| CVE-2025-0001 | libc | 2.0.0 | — |", summary)

    def test_informe_sin_vulnerabilidades_muestra_cero(self):
        summary = summarize_trivy_report.render_summary(
            {"ArtifactName": "securefindings-api:ci", "Results": []}
        )

        self.assertIn("| Total | 0 |", summary)
        self.assertIn("no contiene vulnerabilidades", summary)

    def test_escapa_separadores_markdown_en_objetivo(self):
        report = {
            "Results": [
                {
                    "Target": "paquete|alterado",
                    "Vulnerabilities": [
                        {
                            "VulnerabilityID": "CVE-2025-0003",
                            "PkgName": "paquete",
                            "InstalledVersion": "1",
                            "Severity": "MEDIUM",
                        }
                    ],
                }
            ]
        }

        summary = summarize_trivy_report.render_summary(report)

        self.assertIn("paquete&#124;alterado", summary)
        self.assertNotIn("| paquete|alterado |", summary)

    def test_limita_detalle_sin_perder_el_total(self):
        report = {
            "Results": [
                {
                    "Target": "app.jar",
                    "Vulnerabilities": [
                        {
                            "VulnerabilityID": f"CVE-2025-{index:04d}",
                            "PkgName": "dependency",
                            "InstalledVersion": "1",
                            "Severity": "LOW",
                        }
                        for index in range(3)
                    ],
                }
            ]
        }

        summary = summarize_trivy_report.render_summary(report, max_findings=2)

        self.assertIn("| Total | 3 |", summary)
        self.assertIn("Se muestran 2 de 3 hallazgos", summary)

    def test_resume_secretos_sin_exponer_el_valor_detectado(self):
        secret_value = "valor-secreto-de-prueba"
        report = {
            "Results": [
                {
                    "Target": "application.jar",
                    "Secrets": [{"RuleID": "generic-api-key", "Match": secret_value}],
                }
            ]
        }

        summary = summarize_trivy_report.render_summary(report)

        self.assertIn("**Total** 1", summary)
        self.assertIn("Los valores detectados no se muestran", summary)
        self.assertNotIn(secret_value, summary)

    def test_sanitiza_el_informe_y_conserva_solo_metadatos_de_secretos(self):
        secret_value = "valor-secreto-de-prueba"
        report = {
            "Results": [
                {
                    "Target": "application.jar",
                    "Secrets": [
                        {
                            "RuleID": "generic-api-key",
                            "Category": "secret",
                            "Severity": "HIGH",
                            "StartLine": 17,
                            "EndLine": 17,
                            "Match": secret_value,
                            "Title": f"Detección {secret_value}",
                            "Code": {"Lines": [{"Content": secret_value}]},
                            "CampoDesconocido": secret_value,
                        }
                    ],
                }
            ]
        }

        sanitized = summarize_trivy_report.sanitize_report(report)
        sanitized_secret = sanitized["Results"][0]["Secrets"][0]
        serialized = json.dumps(sanitized, ensure_ascii=False)

        self.assertEqual(
            {
                "RuleID": "generic-api-key",
                "Category": "secret",
                "Severity": "HIGH",
                "StartLine": 17,
                "EndLine": 17,
            },
            sanitized_secret,
        )
        self.assertNotIn(secret_value, serialized)
        self.assertIn("Secrets", serialized)

    def test_rechaza_estructura_results_invalida(self):
        with self.assertRaises(ValueError):
            summarize_trivy_report.render_summary({"Results": {}})


if __name__ == "__main__":
    unittest.main()
