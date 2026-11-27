package ca.utoronto.studycompanion.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.poi.xslf.usermodel.XMLSlideShow;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DocumentExtractorTest {
    private final DocumentExtractor extractor = new DocumentExtractor();

    @Test
    void extractsPdfTextWithPageReferences(@TempDir Path tempDirectory) throws Exception {
        Path pdfFile = tempDirectory.resolve("lecture.pdf");
        try (PDDocument document = new PDDocument()) {
            document.addPage(new PDPage());
            try (PDPageContentStream content = new PDPageContentStream(document, document.getPage(0))) {
                content.beginText();
                content.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                content.newLineAtOffset(72, 720);
                content.showText("Wave equations describe how disturbances travel through a medium.");
                content.endText();
            }
            document.save(pdfFile.toFile());
        }

        var sections = extractor.extract(pdfFile, "lecture.pdf");
        assertThat(sections).hasSize(1);
        assertThat(sections.getFirst().location()).isEqualTo("page 1");
        assertThat(sections.getFirst().text()).contains("Wave equations");
    }

    @Test
    void extractsPowerPointTextWithSlideReferences(@TempDir Path tempDirectory) throws Exception {
        Path pptxFile = tempDirectory.resolve("lecture.pptx");
        try (XMLSlideShow presentation = new XMLSlideShow()) {
            var slide = presentation.createSlide();
            var textBox = slide.createTextBox();
            textBox.setText("Fourier transforms separate a signal into component frequencies.");
            try (var output = Files.newOutputStream(pptxFile)) { presentation.write(output); }
        }

        var sections = extractor.extract(pptxFile, "lecture.pptx");
        assertThat(sections).hasSize(1);
        assertThat(sections.getFirst().location()).isEqualTo("slide 1");
        assertThat(sections.getFirst().text()).contains("Fourier transforms");
    }
}
