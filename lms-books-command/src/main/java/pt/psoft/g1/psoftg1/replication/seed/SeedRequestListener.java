package pt.psoft.g1.psoftg1.replication.seed;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;

@RequiredArgsConstructor
public class SeedRequestListener {
    public static final String ID = "seed-requests";
    private static final Logger LOGGER = LoggerFactory.getLogger(SeedRequestListener.class);

    private final SeedPageReader pageReader;
    private final QueueBarrier barrier;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @RabbitListener(id = ID, queues = "#{seedQueue.name}", autoStartup = "false")
    public String answer(String json) {
        try {
            final SeedRequest request = objectMapper.readValue(json, SeedRequest.class);
            final SeedPage page = barrier.isPassedBy(request.copyId()) ? pageReader.read(request)
                    : pageReader.notReady();
            return objectMapper.writeValueAsString(page);
        } catch (JsonProcessingException | RuntimeException e) {
            LOGGER.error("Could not answer a seed request: {}", e.getMessage());
            return null;
        }
    }
}
