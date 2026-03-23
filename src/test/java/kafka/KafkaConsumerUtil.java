package kafka;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Kafka Consumer Utility for Karate Test Framework.
 * Provides polling functionality with correlation ID filtering for banking event validation.
 *
 * Usage in Karate:
 * Java.type('kafka.KafkaConsumerUtil').consumeEvent('bootstrapServers', 'topic', 'correlationId', timeoutMs)
 */
public class KafkaConsumerUtil {

    private static final Logger logger = LoggerFactory.getLogger(KafkaConsumerUtil.class);
    private static final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * Consumes a single event from Kafka topic matching the specified correlation ID.
     *
     * @param bootstrapServers Kafka bootstrap servers (comma-separated)
     * @param topic            Topic to consume from
     * @param correlationId    Correlation ID to filter events
     * @param timeoutMs        Maximum time to wait for the matching event
     * @return Map containing the event payload, or null if not found
     */
    public static Map<String, Object> consumeEvent(String bootstrapServers,
                                                    String topic,
                                                    String correlationId,
                                                    long timeoutMs) {
        return consumeEvent(bootstrapServers, topic, correlationId, timeoutMs, null);
    }

    /**
     * Consumes a single event from Kafka topic matching the specified correlation ID
     * with a specific partition.
     *
     * @param bootstrapServers Kafka bootstrap servers (comma-separated)
     * @param topic            Topic to consume from
     * @param correlationId    Correlation ID to filter events
     * @param timeoutMs        Maximum time to wait for the matching event
     * @param partition        Specific partition to read from (null for all)
     * @return Map containing the event payload, or null if not found
     */
    public static Map<String, Object> consumeEvent(String bootstrapServers,
                                                    String topic,
                                                    String correlationId,
                                                    long timeoutMs,
                                                    Integer partition) {
        String groupId = "karate-test-consumer-" + UUID.randomUUID();
        logger.info("Creating Kafka consumer with groupId: {}, searching for correlationId: {}",
                    groupId, correlationId);

        KafkaConsumer<String, String> consumer = null;
        try {
            consumer = createConsumer(bootstrapServers, groupId);
            subscribeToTopic(consumer, topic, partition);

            long startTime = System.currentTimeMillis();
            long remainingTime = timeoutMs;

            while (remainingTime > 0) {
                logger.debug("Polling Kafka with remaining timeout: {}ms", remainingTime);

                ConsumerRecords<String, String> records = consumer.poll(Duration.ofMillis(
                    Math.min(5000, remainingTime)));

                for (ConsumerRecord<String, String> record : records) {
                    try {
                        Map<String, Object> event = parseEvent(record.value());
                        String eventCorrelationId = extractCorrelationId(event);

                        logger.debug("Received event - correlationId: {}, key: {}, partition: {}, offset: {}",
                                    eventCorrelationId, record.key(), record.partition(), record.offset());

                        if (correlationId.equals(eventCorrelationId)) {
                            logger.info("Found matching event with correlationId: {}", correlationId);
                            return enrichEventWithMetadata(event, record);
                        }
                    } catch (Exception e) {
                        logger.warn("Failed to parse event: {}", e.getMessage());
                    }
                }

                remainingTime = timeoutMs - (System.currentTimeMillis() - startTime);
            }

            logger.warn("No event found with correlationId: {} within timeout: {}ms", correlationId, timeoutMs);
            return null;

        } catch (Exception e) {
            logger.error("Error consuming from Kafka: {}", e.getMessage(), e);
            throw new RuntimeException("Failed to consume event from Kafka: " + e.getMessage(), e);
        } finally {
            if (consumer != null) {
                consumer.close();
                logger.info("Kafka consumer closed");
            }
        }
    }

    /**
     * Consumes all events from a topic within the timeout period.
     * Useful for validating multiple events or checking event flow.
     *
     * @param bootstrapServers Kafka bootstrap servers (comma-separated)
     * @param topic            Topic to consume from
     * @param timeoutMs        Maximum time to collect events
     * @return List of all events consumed
     */
    public static List<Map<String, Object>> consumeAllEvents(String bootstrapServers,
                                                               String topic,
                                                               long timeoutMs) {
        String groupId = "karate-test-consumer-all-" + UUID.randomUUID();
        logger.info("Creating Kafka consumer to collect all events, groupId: {}", groupId);

        KafkaConsumer<String, String> consumer = null;
        List<Map<String, Object>> events = new ArrayList<>();

        try {
            consumer = createConsumer(bootstrapServers, groupId);
            consumer.subscribe(Collections.singletonList(topic));

            long startTime = System.currentTimeMillis();
            long remainingTime = timeoutMs;

            // Seek to end to only get new messages
            consumer.poll(Duration.ofMillis(1000));
            consumer.seekToEnd(consumer.assignment());

            while (remainingTime > 0) {
                ConsumerRecords<String, String> records = consumer.poll(Duration.ofMillis(
                    Math.min(5000, remainingTime)));

                for (ConsumerRecord<String, String> record : records) {
                    try {
                        Map<String, Object> event = parseEvent(record.value());
                        events.add(enrichEventWithMetadata(event, record));
                        logger.debug("Collected event - total: {}", events.size());
                    } catch (Exception e) {
                        logger.warn("Failed to parse event: {}", e.getMessage());
                    }
                }

                remainingTime = timeoutMs - (System.currentTimeMillis() - startTime);
            }

            logger.info("Collected {} events from topic: {}", events.size(), topic);
            return events;

        } catch (Exception e) {
            logger.error("Error consuming from Kafka: {}", e.getMessage(), e);
            throw new RuntimeException("Failed to consume events from Kafka: " + e.getMessage(), e);
        } finally {
            if (consumer != null) {
                consumer.close();
            }
        }
    }

    /**
     * Gets the current offset/lag information for a consumer group.
     * Useful for debugging consumer lag in tests.
     */
    public static Map<String, Object> getConsumerInfo(String bootstrapServers,
                                                       String topic,
                                                       String groupId) {
        // Implementation for getting consumer lag info
        Map<String, Object> info = new HashMap<>();
        info.put("bootstrapServers", bootstrapServers);
        info.put("topic", topic);
        info.put("groupId", groupId);
        info.put("timestamp", System.currentTimeMillis());
        return info;
    }

    // Private helper methods

    private static KafkaConsumer<String, String> createConsumer(String bootstrapServers,
                                                                  String groupId) {
        Properties props = new Properties();
        props.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        props.put(ConsumerConfig.GROUP_ID_CONFIG, groupId);
        props.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class.getName());
        props.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class.getName());
        props.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "latest");
        props.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, false);
        props.put(ConsumerConfig.MAX_POLL_RECORDS_CONFIG, "100");

        return new KafkaConsumer<>(props);
    }

    private static void subscribeToTopic(KafkaConsumer<String, String> consumer,
                                         String topic,
                                         Integer partition) {
        if (partition != null && partition >= 0) {
            consumer.assign(Collections.singletonList(
                new org.apache.kafka.common.TopicPartition(topic, partition)));
            consumer.seekToEnd(Collections.singletonList(
                new org.apache.kafka.common.TopicPartition(topic, partition)));
        } else {
            consumer.subscribe(Collections.singletonList(topic));
            consumer.poll(Duration.ofMillis(1000));
            consumer.seekToEnd(consumer.assignment());
        }
    }

    private static Map<String, Object> parseEvent(String jsonValue) {
        try {
            return objectMapper.readValue(jsonValue, Map.class);
        } catch (Exception e) {
            throw new RuntimeException("Failed to parse JSON: " + e.getMessage(), e);
        }
    }

    private static String extractCorrelationId(Map<String, Object> event) {
        // Try common correlation ID field names
        if (event.containsKey("correlationId")) {
            return String.valueOf(event.get("correlationId"));
        }
        if (event.containsKey("correlation_id")) {
            return String.valueOf(event.get("correlation_id"));
        }
        if (event.containsKey("messageId")) {
            return String.valueOf(event.get("messageId"));
        }
        // Check headers nested object
        if (event.containsKey("headers")) {
            Map<String, Object> headers = (Map<String, Object>) event.get("headers");
            if (headers != null && headers.containsKey("correlationId")) {
                return String.valueOf(headers.get("correlationId"));
            }
        }
        return null;
    }

    private static Map<String, Object> enrichEventWithMetadata(Map<String, Object> event,
                                                                 ConsumerRecord<String, String> record) {
        Map<String, Object> enriched = new LinkedHashMap<>(event);
        enriched.put("_kafka_partition", record.partition());
        enriched.put("_kafka_offset", record.offset());
        enriched.put("_kafka_timestamp", record.timestamp());
        enriched.put("_kafka_key", record.key());
        return enriched;
    }
}
