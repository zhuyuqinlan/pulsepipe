package com.pulsepipe.api.web;

import com.pulsepipe.api.health.PipelineHealth;
import com.pulsepipe.kafka.consumer.IngestBatchListener;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.pulsepipe.kafka.producer.KafkaEventPublisher;
import com.pulsepipe.mqtt.ingest.MqttIngestService;
import com.pulsepipe.storage.db.TimescaleEventRepository;
import com.pulsepipe.storage.rustfs.RustfsService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Basic health endpoint summarising every pipeline stage.
 */
@Tag(name = "健康检查", description = "管道各阶段运行状态汇总")
@RestController
@RequestMapping("/api")
public class HealthController {

    private final MqttIngestService mqtt;
    private final KafkaEventPublisher publisher;
    private final IngestBatchListener consumerListener;
    private final TimescaleEventRepository repository;
    private final RustfsService rustfs;

    public HealthController(MqttIngestService mqtt, KafkaEventPublisher publisher,
                            IngestBatchListener consumerListener, TimescaleEventRepository repository,
                            RustfsService rustfs) {
        this.mqtt = mqtt;
        this.publisher = publisher;
        this.consumerListener = consumerListener;
        this.repository = repository;
        this.rustfs = rustfs;
    }

    @Operation(summary = "健康检查", description = "汇总 MQTT、Kafka、TimescaleDB、RustFS 各阶段状态，DB 或 MQTT 异常时返回 DEGRADED")
    @GetMapping("/health")
    public PipelineHealth health() {
        boolean dbOk = repository.dbHealthy();
        PipelineHealth health = new PipelineHealth();
        // 同一次响应内只取一份快照，避免 status 与 setMqtt 使用不一致的两次统计
        MqttIngestService.MqttStats mqttStats = mqtt.stats();
        health.setStatus(dbOk && mqttStats.connected() ? "UP" : "DEGRADED");
        health.setMqtt(mqttStats);
        health.setKafkaProducer(publisher.stats());
        health.setKafkaConsumer(consumerListener.stats());
        health.setDatabase(dbOk ? "UP" : "DOWN");
        health.setRustfs(rustfsStatus());
        return health;
    }

    private Map<String, Object> rustfsStatus() {
        Map<String, Object> status = new LinkedHashMap<>();
        if (!rustfs.isConfigured()) {
            status.put("status", "NOT_CONFIGURED");
            return status;
        }
        try {
            boolean exists = rustfs.bucketExists(false);
            status.put("status", exists ? "UP" : "BUCKET_MISSING");
            status.put("endpoint", rustfs.getEndpoint());
            status.put("bucket", rustfs.getBucket());
        } catch (Exception e) {
            status.put("status", "DOWN");
            status.put("error", e.getMessage());
        }
        return status;
    }
}
