package se302.examscheduler.ui.help;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

/**
 * The Help menu opens topics by name, so the manual must contain them.
 *
 * @author Duru
 */
class HelpContentTest {

    private final Map<String, List<String>> topics = HelpWindow.loadTopics();

    @Test
    void manualContainsEveryTopicTheMenuLinksTo() {
        for (String topic : List.of("Quick start", "File formats", "Rules and constraints", "When there is no solution")) {
            assertTrue(topics.containsKey(topic), "missing help topic: " + topic);
        }
        assertEquals("Quick start", topics.keySet().iterator().next(), "the manual opens with the quick start");
    }

    @Test
    void noTopicIsEmpty() {
        topics.forEach((title, lines) ->
                assertFalse(lines.stream().allMatch(String::isBlank), "empty help topic: " + title));
    }

    @Test
    void consecutiveExampleLinesBecomeOneBlock() {
        List<String> formats = topics.get("File formats");
        assertTrue(formats.contains("    ALL OF THE CLASSROOMS; AND THEIR CAPACITIES IN THE SYSTEM\nClassroom_01;40\nClassroom_02;40"),
                formats.toString());
    }
}
