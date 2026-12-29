import sys
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))

import validate_cyclonedx_sbom


class CycloneDxSbomValidationTest(unittest.TestCase):
    def valid_sbom(self):
        return {
            "bomFormat": "CycloneDX",
            "specVersion": "1.6",
            "version": 1,
            "components": [
                {
                    "type": "library",
                    "name": "spring-core",
                    "bom-ref": "pkg:maven/org.springframework/spring-core@6.0.0",
                },
                {
                    "type": "library",
                    "name": "jackson-databind",
                    "bom-ref": "pkg:maven/com.fasterxml.jackson.core/jackson-databind@2.0.0",
                },
            ],
        }

    def test_valida_formato_y_devuelve_el_numero_de_componentes(self):
        component_count = validate_cyclonedx_sbom.validate_sbom(self.valid_sbom())

        self.assertEqual(2, component_count)

    def test_rechaza_un_formato_distinto_de_cyclonedx(self):
        sbom = self.valid_sbom()
        sbom["bomFormat"] = "SPDX"

        with self.assertRaisesRegex(ValueError, "bomFormat"):
            validate_cyclonedx_sbom.validate_sbom(sbom)

    def test_rechaza_una_version_de_especificacion_ausente_o_vacia(self):
        for spec_version in (None, "", "   ", 1.6):
            with self.subTest(spec_version=spec_version):
                sbom = self.valid_sbom()
                sbom["specVersion"] = spec_version

                with self.assertRaisesRegex(ValueError, "specVersion"):
                    validate_cyclonedx_sbom.validate_sbom(sbom)

    def test_rechaza_una_lista_de_componentes_vacia_o_invalida(self):
        for components in ([], {}, None):
            with self.subTest(components=components):
                sbom = self.valid_sbom()
                sbom["components"] = components

                with self.assertRaisesRegex(ValueError, "componentes"):
                    validate_cyclonedx_sbom.validate_sbom(sbom)

    def test_rechaza_componentes_sin_nombre_o_tipo(self):
        for missing_field in ("name", "type"):
            with self.subTest(missing_field=missing_field):
                sbom = self.valid_sbom()
                del sbom["components"][0][missing_field]

                with self.assertRaisesRegex(ValueError, missing_field):
                    validate_cyclonedx_sbom.validate_sbom(sbom)

    def test_rechaza_referencias_de_componente_duplicadas(self):
        sbom = self.valid_sbom()
        sbom["components"][1]["bom-ref"] = sbom["components"][0]["bom-ref"]

        with self.assertRaisesRegex(ValueError, "repetido"):
            validate_cyclonedx_sbom.validate_sbom(sbom)

    def test_rechaza_una_version_de_bom_no_positiva_o_no_entera(self):
        for version in (0, -1, "1", True):
            with self.subTest(version=version):
                sbom = self.valid_sbom()
                sbom["version"] = version

                with self.assertRaisesRegex(ValueError, "version"):
                    validate_cyclonedx_sbom.validate_sbom(sbom)


if __name__ == "__main__":
    unittest.main()
