package ca.utoronto.studycompanion.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Locale;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import ca.utoronto.studycompanion.service.AiTextGenerator.TranscriptSegment;

@Service
public class MediaTranscriptionService {
    private final AiTextGenerator ai;
    private final String ffmpegPath;

    public MediaTranscriptionService(AiTextGenerator ai,
                                     @Value("${app.media.ffmpeg-path:ffmpeg}") String ffmpegPath) {
        this.ai = ai;
        this.ffmpegPath = ffmpegPath;
    }

    public boolean isConfigured() { return ai.isTranscriptionConfigured(); }

    public List<DocumentExtractor.Section> transcribe(Path source, String filename) throws IOException, InterruptedException {
        Path audio = source;
        boolean temporaryAudio = isVideo(filename);
        if (temporaryAudio) audio = extractAudio(source);
        try {
            return toSections(ai.transcribe(audio));
        } finally {
            if (temporaryAudio) Files.deleteIfExists(audio);
        }
    }

    static List<DocumentExtractor.Section> toSections(List<TranscriptSegment> segments) {
        return segments.stream().filter(segment -> segment.text() != null && !segment.text().isBlank())
                .map(segment -> new DocumentExtractor.Section(
                        "time " + timestamp(segment.startSeconds()) + "–" + timestamp(segment.endSeconds()), segment.text()))
                .toList();
    }

    static String timestamp(double seconds) {
        long total = Math.max(0, (long) seconds);
        long hours = total / 3600;
        long minutes = (total % 3600) / 60;
        long remaining = total % 60;
        return hours > 0 ? String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, remaining)
                : String.format(Locale.ROOT, "%02d:%02d", minutes, remaining);
    }

    private Path extractAudio(Path video) throws IOException, InterruptedException {
        Path wav = Files.createTempFile("study-companion-audio-", ".wav");
        Process process = null;
        boolean extracted = false;
        try {
            process = new ProcessBuilder(ffmpegPath, "-nostdin", "-hide_banner", "-loglevel", "error", "-y",
                    "-i", video.toString(), "-vn", "-ac", "1", "-ar", "16000", "-f", "wav", wav.toString())
                    .redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
            if (!process.waitFor(Duration.ofMinutes(3).toMillis(), java.util.concurrent.TimeUnit.MILLISECONDS)) {
                process.destroyForcibly();
                throw new IOException("Video audio extraction timed out after 3 minutes.");
            }
            if (process.exitValue() != 0 || Files.size(wav) == 0) {
                throw new IOException("Could not extract audio from this video. Check FFmpeg and the media file.");
            }
            extracted = true;
            return wav;
        } catch (IOException exception) {
            if (exception instanceof java.io.FileNotFoundException || exception.getMessage() != null && exception.getMessage().contains("CreateProcess")) {
                throw new IOException("FFmpeg was not found. Install FFmpeg or set FFMPEG_PATH to its executable.", exception);
            }
            throw exception;
        } finally {
            if (process != null && process.isAlive()) process.destroyForcibly();
            if (!extracted) Files.deleteIfExists(wav);
        }
    }

    private boolean isVideo(String filename) {
        return switch (DocumentExtractor.extension(filename)) {
            case "mp4", "mov", "webm", "mpeg", "m4v", "mkv", "avi" -> true;
            default -> false;
        };
    }
}
