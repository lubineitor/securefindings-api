import sys
import tempfile
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))

import validate_github_action_pins


class GitHubActionPinValidationTest(unittest.TestCase):
    def write_workflow(self, directory, filename, content):
        path = Path(directory) / filename
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(content, encoding="utf-8")
        return path

    def test_acepta_un_commit_sha_completo_con_comentario_de_version(self):
        with tempfile.TemporaryDirectory() as temporary_directory:
            workflow = self.write_workflow(
                temporary_directory,
                "ci.yml",
                "steps:\n"
                "  - uses: actions/checkout@"
                "3d3c42e5aac5ba805825da76410c181273ba90b1 # v7\n",
            )

            violations = validate_github_action_pins.find_unpinned_actions(workflow)

            self.assertEqual([], violations)

    def test_rechaza_una_referencia_por_etiqueta(self):
        with tempfile.TemporaryDirectory() as temporary_directory:
            workflow = self.write_workflow(
                temporary_directory,
                "ci.yml",
                "steps:\n  - uses: actions/checkout@v7\n",
            )

            violations = validate_github_action_pins.find_unpinned_actions(workflow)

            self.assertEqual(1, len(violations))
            self.assertIn("actions/checkout@v7", violations[0])
            self.assertIn(":2:", violations[0])

    def test_ignora_acciones_locales_del_repositorio(self):
        with tempfile.TemporaryDirectory() as temporary_directory:
            workflow = self.write_workflow(
                temporary_directory,
                "ci.yml",
                "steps:\n  - uses: ./.github/actions/local-check\n",
            )

            violations = validate_github_action_pins.find_unpinned_actions(workflow)

            self.assertEqual([], violations)

    def test_acepta_imagen_docker_fijada_por_digest(self):
        reference = (
            "docker://ghcr.io/example/action:1.0@sha256:"
            + "a" * 64
        )

        self.assertTrue(
            validate_github_action_pins.is_pinned_reference(reference)
        )

    def test_rechaza_imagen_docker_fijada_solo_por_etiqueta(self):
        reference = "docker://ghcr.io/example/action:1.0"

        self.assertFalse(
            validate_github_action_pins.is_pinned_reference(reference)
        )

    def test_valida_archivos_yaml_y_yml_de_forma_recursiva(self):
        with tempfile.TemporaryDirectory() as temporary_directory:
            self.write_workflow(
                temporary_directory,
                "ci.yml",
                "steps:\n  - uses: actions/checkout@"
                "3d3c42e5aac5ba805825da76410c181273ba90b1\n",
            )
            self.write_workflow(
                temporary_directory,
                "nested/codeql.yaml",
                "steps:\n  - uses: ./.github/actions/local-check\n",
            )

            violations = validate_github_action_pins.find_workflow_violations(
                Path(temporary_directory)
            )

            self.assertEqual([], violations)

    def test_rechaza_un_directorio_sin_workflows(self):
        with tempfile.TemporaryDirectory() as temporary_directory:
            with self.assertRaisesRegex(ValueError, "No se encontraron"):
                validate_github_action_pins.find_workflow_violations(
                    Path(temporary_directory)
                )


if __name__ == "__main__":
    unittest.main()
