package ca.utoronto.studycompanion.service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.hslf.usermodel.HSLFSlide;
import org.apache.poi.hslf.usermodel.HSLFSlideShow;
import org.apache.poi.hslf.usermodel.HSLFTextShape;
import org.apache.poi.sl.usermodel.Shape;
import org.apache.poi.sl.usermodel.TextShape;
import org.apache.poi.xslf.usermodel.XMLSlideShow;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.springframework.stereotype.Component;

@Component
public class DocumentExtractor {
    public record Section(String location, String text) { }

    public List<Section> extract(Path file, String filename) throws IOException {
        String extension = extension(filename);
        return switch (extension) {
            case "pdf" -> extractPdf(file);
            case "pptx" -> extractPptx(file);
            case "ppt" -> extractPpt(file);
            case "docx" -> extractDocx(file);
            case "txt", "md" -> extractText(file);
            default -> throw new IOException("This file type is not supported for text extraction.");
        };
    }

    private List<Section> extractPdf(Path file) throws IOException {
        List<Section> result = new ArrayList<>();
        try (var document = Loader.loadPDF(file.toFile())) {
            PDFTextStripper stripper = new PDFTextStripper();
            for (int page = 1; page <= document.getNumberOfPages(); page++) {
                stripper.setStartPage(page);
                stripper.setEndPage(page);
                addIfNotBlank(result, "page " + page, stripper.getText(document));
            }
        }
        return result;
    }

    private List<Section> extractPptx(Path file) throws IOException {
        List<Section> result = new ArrayList<>();
        try (XMLSlideShow deck = new XMLSlideShow(Files.newInputStream(file))) {
            int number = 1;
            for (var slide : deck.getSlides()) {
                StringBuilder text = new StringBuilder();
                for (Shape shape : slide.getShapes()) {
                    if (shape instanceof TextShape<?, ?> textShape && textShape.getText() != null) {
                        text.append(textShape.getText()).append('\n');
                    }
                }
                addIfNotBlank(result, "slide " + number++, text.toString());
            }
        }
        return result;
    }

    private List<Section> extractPpt(Path file) throws IOException {
        List<Section> result = new ArrayList<>();
        try (HSLFSlideShow deck = new HSLFSlideShow(Files.newInputStream(file))) {
            int number = 1;
            for (HSLFSlide slide : deck.getSlides()) {
                StringBuilder text = new StringBuilder();
                for (var shape : slide.getShapes()) {
                    if (shape instanceof HSLFTextShape textShape && textShape.getText() != null) {
                        text.append(textShape.getText()).append('\n');
                    }
                }
                addIfNotBlank(result, "slide " + number++, text.toString());
            }
        }
        return result;
    }

    private List<Section> extractDocx(Path file) throws IOException {
        List<Section> result = new ArrayList<>();
        try (XWPFDocument document = new XWPFDocument(Files.newInputStream(file))) {
            int paragraph = 1;
            for (var item : document.getParagraphs()) {
                addIfNotBlank(result, "paragraph " + paragraph++, item.getText());
            }
            int tableNumber = 1;
            for (var table : document.getTables()) {
                int rowNumber = 1;
                for (var row : table.getRows()) {
                    String text = String.join(" | ", row.getTableCells().stream()
                            .map(cell -> cell.getText()).toList());
                    addIfNotBlank(result, "table " + tableNumber + ", row " + rowNumber++, text);
                }
                tableNumber++;
            }
        }
        return result;
    }

    private List<Section> extractText(Path file) throws IOException {
        List<Section> result = new ArrayList<>();
        String content = Files.readString(file, StandardCharsets.UTF_8);
        int paragraph = 1;
        for (String part : content.split("\\R\\s*\\R")) {
            addIfNotBlank(result, "paragraph " + paragraph++, part);
        }
        if (result.isEmpty()) addIfNotBlank(result, "document", content);
        return result;
    }

    private void addIfNotBlank(List<Section> target, String location, String content) {
        String normalized = content == null ? "" : content.replace('\u0000', ' ').trim();
        if (!normalized.isBlank()) target.add(new Section(location, normalized));
    }

    public static String extension(String filename) {
        int dot = filename.lastIndexOf('.');
        return dot < 0 ? "" : filename.substring(dot + 1).toLowerCase(Locale.ROOT);
    }
}
