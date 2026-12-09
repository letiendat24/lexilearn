package com.lexilearn.app;

import org.junit.Test;
import static org.junit.Assert.assertEquals;
import com.lexilearn.app.model.Topic;

public class PackageUnitTest {
    @Test public void topicKeepsItsWordCount() {
        Topic topic = new Topic(1, "Travel", "", "travel", "#3F51B5", 6, 0);
        assertEquals(6, topic.wordCount);
    }
}
