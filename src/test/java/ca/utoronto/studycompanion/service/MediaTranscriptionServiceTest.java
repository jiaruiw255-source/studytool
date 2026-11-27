package ca.utoronto.studycompanion.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

class MediaTranscriptionServiceTest {
    @Test
    void transcriptSegmentsKeepTimeLocationsForSearchCitations() {
        var sections = MediaTranscriptionService.toSections(List.of(
                new AiTextGenerator.TranscriptSegment(2, 7.9, "First concept."),
                new AiTextGenerator.TranscriptSegment(3661, 3670, "Second concept.")));

        assertThat(sections).extracting(DocumentExtractor.Section::location)
                .containsExactly("time 00:02–00:07", "time 1:01:01–1:01:10");
        assertThat(sections).extracting(DocumentExtractor.Section::text)
                .containsExactly("First concept.", "Second concept.");
    }

    @Test
    void supportsMinuteAndHourTimestampFormatting() {
        assertThat(MediaTranscriptionService.timestamp(65)).isEqualTo("01:05");
        assertThat(MediaTranscriptionService.timestamp(3665)).isEqualTo("1:01:05");
    }
}
