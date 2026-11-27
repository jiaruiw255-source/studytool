package ca.utoronto.studycompanion.service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import ca.utoronto.studycompanion.domain.ContentChunk;
import ca.utoronto.studycompanion.domain.Course;
import ca.utoronto.studycompanion.domain.Material;
import ca.utoronto.studycompanion.domain.StudyArtifact;
import ca.utoronto.studycompanion.repository.ContentChunkRepository;
import ca.utoronto.studycompanion.repository.MaterialRepository;
import ca.utoronto.studycompanion.repository.StudyArtifactRepository;

@Service
public class StudyAssistantService {
    public record Citation(String filename, String location, String excerpt) { }
    public record Answer(String answer, List<Citation> citations, boolean aiGenerated) { }

    private static final Pattern WORDS = Pattern.compile("[^\\p{L}\\p{N}]+");
    private final CourseService courses;
    private final ContentChunkRepository chunks;
    private final MaterialRepository materials;
    private final StudyArtifactRepository artifacts;
    private final AiTextGenerator ai;
    private final ObjectMapper json;

    public StudyAssistantService(CourseService courses, ContentChunkRepository chunks,
                                 MaterialRepository materials, StudyArtifactRepository artifacts,
                                 AiTextGenerator ai, ObjectMapper json) {
        this.courses = courses;
        this.chunks = chunks;
        this.materials = materials;
        this.artifacts = artifacts;
        this.ai = ai;
        this.json = json;
    }

    public Answer ask(UUID courseId, String ownerId, String question) {
        Course course = courses.getOwned(courseId, ownerId);
        List<ContentChunk> matches = retrieve(courseId, ownerId, question, 5);
        if (matches.isEmpty()) {
            return new Answer("I could not find enough evidence in this course's uploaded materials to answer that. " +
                    "Try adding relevant course notes or asking about a specific topic.", List.of(), false);
        }
        List<Citation> citations = citations(matches);
        String evidence = formatEvidence(matches);
        String answer = ai.generate("Answer the student's question: " + question +
                "\nKeep the answer concise and suitable for the course " + course.getTitle() + ".", evidence);
        boolean aiGenerated = answer != null;
        if (!aiGenerated) {
            answer = "I found these relevant passages in your course materials. Review the cited sections for the " +
                    "answer, or configure an approved AI provider to generate a synthesized explanation.";
        }
        return new Answer(answer, citations, aiGenerated);
    }

    public StudyArtifact createArtifact(UUID courseId, String ownerId, String type) {
        Course course = courses.getOwned(courseId, ownerId);
        String normalized = type == null ? "" : type.trim().toLowerCase(Locale.ROOT);
        Set<String> accepted = Set.of("summary", "study-guide", "flashcards", "quiz");
        if (!accepted.contains(normalized)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Choose summary, study-guide, flashcards, or quiz.");
        }
        List<ContentChunk> source = chunks.findAllByCourseIdAndOwnerId(courseId, ownerId);
        if (source.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Upload and process course materials first.");
        }
        String evidence = formatEvidence(source.subList(0, Math.min(source.size(), 24)));
        String title = switch (normalized) {
            case "study-guide" -> "Study guide — " + course.getTitle();
            case "flashcards" -> "Flashcards — " + course.getTitle();
            case "quiz" -> "Practice quiz — " + course.getTitle();
            default -> "Course summary — " + course.getTitle();
        };
        String instruction = switch (normalized) {
            case "study-guide" -> "Create a concise English study guide with key concepts and review prompts. Cite the supplied source labels.";
            case "flashcards" -> "Return ONLY valid JSON with shape {\"cards\":[{\"question\":\"...\",\"answer\":\"...\",\"source\":\"...\"}]}. Create up to 12 useful English flashcards. Use only the supplied evidence and include a source label on every card.";
            case "quiz" -> "Return ONLY valid JSON with shape {\"questions\":[{\"question\":\"...\",\"answer\":\"...\",\"explanation\":\"...\",\"source\":\"...\"}]}. Create up to 10 open-response English practice questions. Use only supplied evidence and include the answer, a short explanation, and source label for each.";
            default -> "Write a concise English summary of the course excerpts with key ideas and source labels.";
        };
        String content = ai.generate(instruction, evidence);
        if (normalized.equals("flashcards") || normalized.equals("quiz")) {
            content = normalizeStudySet(normalized, content, source);
        } else if (content == null) content = fallbackArtifact(normalized, source);
        return artifacts.save(new StudyArtifact(courseId, ownerId, normalized, title, content));
    }

    private String normalizeStudySet(String type, String generated, List<ContentChunk> source) {
        if (generated != null) {
            String candidate = generated.trim().replaceFirst("(?s)^```(?:json)?\\s*", "").replaceFirst("\\s*```$", "");
            try {
                JsonNode root = json.readTree(candidate);
                JsonNode items = root == null ? null : root.get(type.equals("flashcards") ? "cards" : "questions");
                if (items != null && items.isArray() && !items.isEmpty()) {
                    boolean valid = true;
                    for (JsonNode item : items) {
                        if (!item.isObject() || item.path("question").asText().isBlank()
                                || item.path("answer").asText().isBlank()) { valid = false; break; }
                    }
                    if (valid) return candidate;
                }
            } catch (JsonProcessingException ignored) { }
        }
        return fallbackStudySet(type, source);
    }

    private String fallbackStudySet(String type, List<ContentChunk> source) {
        List<java.util.Map<String, String>> items = new ArrayList<>();
        int count = Math.min(source.size(), type.equals("flashcards") ? 12 : 10);
        for (int index = 0; index < count; index++) {
            ContentChunk chunk = source.get(index);
            String filename = materials.findByIdAndOwnerId(chunk.getMaterialId(), chunk.getOwnerId())
                    .map(Material::getFilename).orElse("Course material");
            String answer = chunk.getText().length() > 600 ? chunk.getText().substring(0, 600) + "…" : chunk.getText();
            String location = filename + " · " + chunk.getSourceLocation();
            if (type.equals("flashcards")) {
                items.add(java.util.Map.of("question", "What is the key idea in " + location + "?",
                        "answer", answer, "source", location));
            } else {
                items.add(java.util.Map.of("question", "Explain the key idea covered in " + location + ".",
                        "answer", answer, "explanation", "This answer is quoted from the indexed course material.",
                        "source", location));
            }
        }
        try { return json.writeValueAsString(java.util.Map.of(type.equals("flashcards") ? "cards" : "questions", items)); }
        catch (JsonProcessingException exception) { throw new IllegalStateException("Could not create a study set.", exception); }
    }

    public List<StudyArtifact> listArtifacts(UUID courseId, String ownerId) {
        courses.getOwned(courseId, ownerId);
        return artifacts.findAllByCourseIdAndOwnerIdOrderByCreatedAtDesc(courseId, ownerId);
    }

    private List<ContentChunk> retrieve(UUID courseId, String ownerId, String query, int limit) {
        List<String> terms = WORDS.splitAsStream(query.toLowerCase(Locale.ROOT))
                .filter(word -> word.length() > 2).distinct().toList();
        if (terms.isEmpty()) return List.of();
        return chunks.findAllByCourseIdAndOwnerId(courseId, ownerId).stream()
                .map(chunk -> new ScoredChunk(chunk, score(chunk.getText(), terms)))
                .filter(result -> result.score > 0)
                .sorted(Comparator.comparingInt(ScoredChunk::score).reversed())
                .limit(limit).map(ScoredChunk::chunk).toList();
    }

    private int score(String text, List<String> terms) {
        String normalized = text.toLowerCase(Locale.ROOT);
        return terms.stream().mapToInt(term -> count(normalized, term)).sum();
    }

    private int count(String text, String needle) {
        int count = 0;
        int index = 0;
        while ((index = text.indexOf(needle, index)) >= 0) { count++; index += needle.length(); }
        return count;
    }

    private List<Citation> citations(List<ContentChunk> source) {
        List<Citation> result = new ArrayList<>();
        for (ContentChunk chunk : source) {
            String filename = materials.findByIdAndOwnerId(chunk.getMaterialId(), chunk.getOwnerId())
                    .map(Material::getFilename).orElse("Course material");
            String excerpt = chunk.getText().length() > 420 ? chunk.getText().substring(0, 420) + "…" : chunk.getText();
            result.add(new Citation(filename, chunk.getSourceLocation(), excerpt));
        }
        return result;
    }

    private String formatEvidence(List<ContentChunk> source) {
        StringBuilder result = new StringBuilder();
        for (ContentChunk chunk : source) {
            String filename = materials.findByIdAndOwnerId(chunk.getMaterialId(), chunk.getOwnerId())
                    .map(Material::getFilename).orElse("Course material");
            result.append("[Source: ").append(filename).append(", ").append(chunk.getSourceLocation())
                    .append("]\n").append(chunk.getText()).append("\n\n");
        }
        return result.toString();
    }

    private String fallbackArtifact(String type, List<ContentChunk> source) {
        StringBuilder result = new StringBuilder();
        result.append("Generated from uploaded course materials. Configure an approved AI provider for synthesized content.\n\n");
        int count = Math.min(source.size(), type.equals("flashcards") || type.equals("quiz") ? 12 : 10);
        for (int index = 0; index < count; index++) {
            ContentChunk chunk = source.get(index);
            String filename = materials.findByIdAndOwnerId(chunk.getMaterialId(), chunk.getOwnerId())
                    .map(Material::getFilename).orElse("Course material");
            String excerpt = chunk.getText().length() > 350 ? chunk.getText().substring(0, 350) + "…" : chunk.getText();
            if (type.equals("flashcards")) {
                result.append("### Card ").append(index + 1).append("\n**Question:** What key idea is explained in ")
                        .append(filename).append(" ( ").append(chunk.getSourceLocation()).append(" )?\n")
                        .append("**Answer:** ").append(excerpt).append("\n\n");
            } else if (type.equals("quiz")) {
                result.append("### Question ").append(index + 1).append("\nExplain the key idea in ")
                        .append(filename).append(" ( ").append(chunk.getSourceLocation()).append(" ).\n")
                        .append("**Answer key:** ").append(excerpt).append("\n\n");
            } else {
                result.append("- **").append(filename).append(" — ").append(chunk.getSourceLocation())
                        .append("**: ").append(excerpt).append("\n");
            }
        }
        return result.toString();
    }

    private record ScoredChunk(ContentChunk chunk, int score) { }
}
