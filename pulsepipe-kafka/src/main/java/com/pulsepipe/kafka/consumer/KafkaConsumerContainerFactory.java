package com.pulsepipe.kafka.consumer;

import com.pulsepipe.kafka.config.KafkaPipelineProperties;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.listener.ConcurrentMessageListenerContainer;
import org.springframework.kafka.listener.ContainerProperties;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.HashMap;
import java.util.Map;

/**
 * Builds the consumer container. Key guarantees:
 * <ul>
 *   <li>{@code enable.auto.commit=false} — offsets are committed only after
 *       the storage handler succeeds (AckMode.MANUAL_IMMEDIATE).</li>
 *   <li>Batch consumption via {@code max.poll.records}.</li>
 *   <li>Consumer group semantics allow horizontal scale-out.</li>
 * </ul>
 *
 * <p>Spring Kafka 不会关闭通过 {@code setListenerTaskExecutor} 传入的外部执行器，
 * 因此执行器由本工厂持有并在 {@link #destroy()} 中显式关闭，避免线程泄漏。</p>
 */
public class KafkaConsumerContainerFactory implements InitializingBean, DisposableBean {

    private static final Logger log = LoggerFactory.getLogger(KafkaConsumerContainerFactory.class);

    private final KafkaPipelineProperties props;
    private final ThreadPoolTaskExecutor listenerExecutor;

    public KafkaConsumerContainerFactory(KafkaPipelineProperties props) {
        this.props = props;
        // 工厂持有执行器，所有容器实例复用；core/max pool 与并发度一致
        this.listenerExecutor = new ThreadPoolTaskExecutor();
        this.listenerExecutor.setThreadNamePrefix("kafka-ingest-");
        this.listenerExecutor.setCorePoolSize(props.getConsumer().getConcurrency());
        this.listenerExecutor.setMaxPoolSize(props.getConsumer().getConcurrency());
    }

    @Override
    public void afterPropertiesSet() {
        // 由 Spring 生命周期初始化；避免与构造函数重复 initialize()
        listenerExecutor.initialize();
    }

    public ConcurrentMessageListenerContainer<String, String> create(IngestBatchListener listener) {
        // 兼容非 Spring 直接 new 的场景；Spring 下 afterPropertiesSet 已完成初始化
        if (listenerExecutor.getThreadPoolExecutor() == null) {
            listenerExecutor.initialize();
        }
        Map<String, Object> consumerProps = new HashMap<>();
        consumerProps.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, props.getBootstrapServers());
        consumerProps.put(ConsumerConfig.GROUP_ID_CONFIG, props.getConsumer().getGroupId());
        consumerProps.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class.getName());
        consumerProps.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class.getName());
        consumerProps.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, false);
        consumerProps.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        consumerProps.put(ConsumerConfig.MAX_POLL_RECORDS_CONFIG, props.getConsumer().getMaxPollRecords());
        consumerProps.put(ConsumerConfig.MAX_POLL_INTERVAL_MS_CONFIG, 300_000);

        DefaultKafkaConsumerFactory<String, String> consumerFactory =
                new DefaultKafkaConsumerFactory<>(consumerProps);

        ContainerProperties containerProps = new ContainerProperties(props.getTopic());
        containerProps.setAckMode(ContainerProperties.AckMode.MANUAL_IMMEDIATE);
        containerProps.setMessageListener(listener);

        ConcurrentMessageListenerContainer<String, String> container =
                new ConcurrentMessageListenerContainer<>(consumerFactory, containerProps);
        container.setConcurrency(props.getConsumer().getConcurrency());

        container.getContainerProperties().setListenerTaskExecutor(listenerExecutor);
        log.info("Kafka consumer container configured: topic={}, group={}, concurrency={}, maxPollRecords={}",
                props.getTopic(), props.getConsumer().getGroupId(),
                props.getConsumer().getConcurrency(), props.getConsumer().getMaxPollRecords());
        return container;
    }

    @Override
    public void destroy() {
        // Spring Kafka 不会关闭外部传入的执行器，需由工厂显式关闭
        listenerExecutor.shutdown();
    }
}
