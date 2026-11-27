import pathlib
import unittest


ROOT = pathlib.Path(__file__).resolve().parents[1]


class ProductDesignDocumentTests(unittest.TestCase):
    def test_document_covers_core_product_sections(self):
        document = (ROOT / "PRODUCT_DESIGN.md").read_text(encoding="utf-8-sig")
        for heading in (
            "## 产品方向",
            "## 目标用户",
            "## 核心体验",
            "## 主要功能",
            "## 第一版范围",
            "## 技术方向",
        ):
            with self.subTest(heading=heading):
                self.assertIn(heading, document)

    def test_document_preserves_key_requirements(self):
        document = (ROOT / "PRODUCT_DESIGN.md").read_text(encoding="utf-8-sig")
        for requirement in (
            "U of T",
            "学生和教师",
            "使用英文",
            "PPT/PPTX",
            "音频和视频",
            "页码或音视频时间戳",
            "Spring Boot",
        ):
            with self.subTest(requirement=requirement):
                self.assertIn(requirement, document)


if __name__ == "__main__":
    unittest.main()
