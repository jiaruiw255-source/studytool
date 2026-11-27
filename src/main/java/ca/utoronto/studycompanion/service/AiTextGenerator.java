package ca.utoronto.studycompanion.service;

import java.util.List;
import java.util.Map;
import java.nio.file.Path;

import org.springframework.core.io.FileSystemResource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class AiTextGenerator {
    public record TranscriptSegment(double startSeconds, double endSeconds, String text) { }
    private final RestClient client;
    private final String model;
    private final String transcriptionModel;

    public AiTextGenerator(@Value("${app.ai.base-url:}") String baseUrl,
                           @Value("${app.ai.api-key:}") String apiKey,
                           @Value("${app.ai.model:}") String model,
                           @Value("${app.ai.transcription-model:whisper-1}") String transcriptionModel) {
        this.model = model;
        this.transcriptionModel = transcriptionModel;
        this.client = baseUrl.isBlank() || apiKey.isBlank() ? null
                : RestClient.builder().baseUrl(baseUrl.replaceAll("/$", ""))
                    .defaultHeader("Authorization", "Bearer " + apiKey).build();
    }

    public boolean isConfigured() { return client != null && !model.isBlank(); }
    public boolean isTranscriptionConfigured() { return client != null && !transcriptionModel.isBlank(); }

    @SuppressWarnings("unchecked")
    public List<TranscriptSegment> transcribe(Path file) {
        if (!isTranscriptionConfigured()) throw new IllegalStateException("Set AI_BASE_URL and AI_API_KEY to enable transcription.");
        MultiValueMap<String, Object> request = new LinkedMultiValueMap<>();
        request.add("model", transcriptionModel);
        request.add("response_format", "verbose_json");
        request.add("timestamp_granularities[]", "segment");
        request.add("file", new FileSystemResource(file));
        Map<String, Object> response = client.post().uri("/audio/transcriptions")
                .contentType(MediaType.MULTIPART_FORM_DATA).body(request).retrieve().body(Map.class);
        if (response == null || !(response.get("segments") instanceof List<?> segments) || segments.isEmpty()) {
            throw new IllegalStateException("The transcription provider did not return timestamped segments.");
        }
        return segments.stream().filter(Map.class::isInstance).map(Map.class::cast).map(segment -> {
            Object start = segment.get("start"), end = segment.get("end"), text = segment.get("text");
            if (!(start instanceof Number from) || !(end instanceof Number to) || !(text instanceof String words) || words.isBlank()) return null;
            return new TranscriptSegment(from.doubleValue(), to.doubleValue(), words.trim());
        }).filter(java.util.Objects::nonNull).toList();
    }

    @SuppressWarnings("unchecked")
    public String generate(String instruction, String sourceText) {
        if (!isConfigured()) return null;
        Map<String, Object> request = Map.of(
                "model", model,
                "temperature", 0.2,
                "messages", List.of(
                        Map.of("role", "system", "content", "You are a careful university study assistant. " +
                                "Answer only from the supplied course excerpts. If they do not contain enough evidence, " +
                                "say so plainly. Do not invent facts or citations."),
                        Map.of("role", "user", "content", instruction + "\n\nCOURSE EXCERPTS:\n" + sourceText)));
        Map<String, Object> response = client.post().uri("/chat/completions")
                .contentType(MediaType.APPLICATION_JSON).body(request).retrieve().body(Map.class);
        if (response == null || !(response.get("choices") instanceof List<?> choices) || choices.isEmpty()) return null;
        Object first = choices.getFirst();
        if (!(first instanceof Map<?, ?> choice) || !(choice.get("message") instanceof Map<?, ?> message)) return null;
        Object content = message.get("content");
        return content instanceof String text && !text.isBlank() ? text.trim() : null;
    }
}
