import pathlib
import unittest


ROOT = pathlib.Path(__file__).resolve().parents[1]


class TechnicalDesignDocumentTests(unittest.TestCase):
    def test_document_covers_architecture_and_delivery(self):
        document = (ROOT / "TECHNICAL_DESIGN.md").read_text(encoding="utf-8-sig")
        for heading in (
            "## 1. 技术目标",
            "## 2. 总体架构",
            "## 3. 主要数据流程",
            "## 4. 安全与隐私边界",
            "## 5. 部署与质量保障",
            "## 6. 实施顺序",
            "## 7. 开发前需确定",
        ):
            with self.subTest(heading=heading):
                self.assertIn(heading, document)

    def test_document_captures_core_technical_constraints(self):
        document = (ROOT / "TECHNICAL_DESIGN.md").read_text(encoding="utf-8-sig")
        for requirement in (
            "Java 21 + Spring Boot",
            "PostgreSQL",
            "pgvector",
            "后台任务",
            "页码或时间戳",
            "当前学生或教师",
            "U of T",
            "GitHub Actions",
        ):
            with self.subTest(requirement=requirement):
                self.assertIn(requirement, document)


if __name__ == "__main__":
    unittest.main()
