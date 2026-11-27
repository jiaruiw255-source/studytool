package ca.utoronto.studycompanion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class StudyCompanionIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;

    @Test
    void learnerCanCreateUploadAskGenerateAndDeleteWithinCourse() throws Exception {
        mvc.perform(get("/api/csrf")).andExpect(status().isOk());

        JsonNode created = json.readTree(mvc.perform(post("/api/courses")
                        .contentType("application/json")
                        .content("""
                                {"title":"BIO120: Cell Biology","courseCode":"BIO120","description":"Cell structure and function"}
                                """))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
        UUID courseId = UUID.fromString(created.get("id").asText());

        JsonNode renamed = json.readTree(mvc.perform(put("/api/courses/{id}", courseId)
                        .contentType("application/json")
                        .content("""
                                {"title":"Cell Biology","courseCode":"BIO120","description":"Cell structure and function"}
                                """))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertThat(renamed.get("title").asText()).isEqualTo("Cell Biology");

        MockMultipartFile file = new MockMultipartFile("file", "lecture-notes.txt", "text/plain",
                "Photosynthesis converts light energy into chemical energy in plants. Chlorophyll absorbs light."
                        .getBytes(StandardCharsets.UTF_8));
        JsonNode uploaded = json.readTree(mvc.perform(multipart("/api/courses/{id}/materials", courseId).file(file))
                .andExpect(status().isAccepted()).andReturn().getResponse().getContentAsString());
        UUID materialId = UUID.fromString(uploaded.get("id").asText());

        MockMultipartFile audio = new MockMultipartFile("file", "lecture-audio.mp3", "audio/mpeg",
                "test audio bytes".getBytes(StandardCharsets.UTF_8));
        JsonNode pendingAudio = json.readTree(mvc.perform(multipart("/api/courses/{id}/materials", courseId).file(audio))
                .andExpect(status().isAccepted()).andReturn().getResponse().getContentAsString());
        UUID audioId = UUID.fromString(pendingAudio.get("id").asText());
        assertThat(pendingAudio.get("status").asText()).isEqualTo("AWAITING_TRANSCRIPTION_PROVIDER");
        mvc.perform(post("/api/materials/{id}/retry", audioId)).andExpect(status().isConflict());

        JsonNode materials = waitForReady(courseId);
        JsonNode readyText = findMaterial(materials, "lecture-notes.txt");
        assertThat(readyText.get("status").asText()).isEqualTo("READY");
        assertThat(findMaterial(materials, "lecture-audio.mp3").get("status").asText())
                .isEqualTo("AWAITING_TRANSCRIPTION_PROVIDER");

        JsonNode answer = json.readTree(mvc.perform(post("/api/courses/{id}/questions", courseId)
                        .contentType("application/json").content("""
                                {"question":"What does photosynthesis convert?"}
                                """))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertThat(answer.get("citations").size()).isPositive();
        assertThat(answer.get("citations").get(0).get("filename").asText()).isEqualTo("lecture-notes.txt");
        assertThat(answer.get("citations").get(0).get("location").asText()).contains("paragraph");

        JsonNode flashcards = json.readTree(mvc.perform(post("/api/courses/{id}/artifacts", courseId)
                        .contentType("application/json").content("{\"type\":\"flashcards\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
        JsonNode cards = json.readTree(flashcards.get("content").asText()).get("cards");
        assertThat(cards).isNotEmpty();
        assertThat(cards.get(0).get("question").asText()).isNotBlank();
        assertThat(cards.get(0).get("answer").asText()).isNotBlank();

        JsonNode quiz = json.readTree(mvc.perform(post("/api/courses/{id}/artifacts", courseId)
                        .contentType("application/json").content("{\"type\":\"quiz\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
        JsonNode questions = json.readTree(quiz.get("content").asText()).get("questions");
        assertThat(questions).isNotEmpty();
        assertThat(questions.get(0).get("answer").asText()).isNotBlank();

        mvc.perform(delete("/api/materials/{id}", materialId)).andExpect(status().isNoContent());
        mvc.perform(delete("/api/materials/{id}", audioId)).andExpect(status().isNoContent());
        mvc.perform(delete("/api/courses/{id}", courseId)).andExpect(status().isNoContent());
        assertThat(mvc.perform(get("/api/courses")).andReturn().getResponse().getContentAsString()).doesNotContain(courseId.toString());
    }

    private JsonNode waitForReady(UUID courseId) throws Exception {
        long deadline = System.currentTimeMillis() + 5000;
        JsonNode response;
        do {
            response = json.readTree(mvc.perform(get("/api/courses/{id}/materials", courseId))
                    .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
            for (JsonNode material : response) {
                if ("lecture-notes.txt".equals(material.get("filename").asText())
                        && "READY".equals(material.get("status").asText())) return response;
            }
            Thread.sleep(50);
        } while (System.currentTimeMillis() < deadline);
        return response;
    }

    private JsonNode findMaterial(JsonNode materials, String filename) {
        for (JsonNode material : materials) if (filename.equals(material.get("filename").asText())) return material;
        throw new AssertionError("Material not found: " + filename);
    }
}
