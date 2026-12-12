package com.cvdcms.config;

import com.cvdcms.entity.vo.BranchRoomTransitionRuleVO;
import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.BeanDescription;
import com.fasterxml.jackson.databind.DeserializationConfig;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.JsonSerializer;
import com.fasterxml.jackson.databind.MapperFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializerProvider;
import com.fasterxml.jackson.databind.deser.BeanDeserializerModifier;
import com.fasterxml.jackson.databind.module.SimpleModule;
import com.fasterxml.jackson.databind.type.CollectionType;
import org.hibernate.cfg.AvailableSettings;
import org.hibernate.type.format.jackson.JacksonJsonFormatMapper;
import org.springframework.boot.hibernate.autoconfigure.HibernatePropertiesCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

@Configuration
public class HibernateJsonConfig {

    @Bean
    public HibernatePropertiesCustomizer hibernateJsonFormatMapperCustomizer() {
        ObjectMapper mapper = new ObjectMapper();
        SimpleModule timeModule = new SimpleModule("JavaTimeIsoModule");

        timeModule.addSerializer(LocalDateTime.class, new JsonSerializer<>() {
            @Override
            public void serialize(LocalDateTime value, JsonGenerator gen, SerializerProvider serializers) throws IOException {
                gen.writeString(value.toString());
            }
        });
        timeModule.addDeserializer(LocalDateTime.class, new JsonDeserializer<>() {
            @Override
            public LocalDateTime deserialize(JsonParser p, DeserializationContext ctxt) throws IOException {
                String text = p.getValueAsString();
                return (text == null || text.isBlank()) ? null : LocalDateTime.parse(text.trim());
            }
        });

        timeModule.addSerializer(LocalDate.class, new JsonSerializer<>() {
            @Override
            public void serialize(LocalDate value, JsonGenerator gen, SerializerProvider serializers) throws IOException {
                gen.writeString(value.toString());
            }
        });
        timeModule.addDeserializer(LocalDate.class, new JsonDeserializer<>() {
            @Override
            public LocalDate deserialize(JsonParser p, DeserializationContext ctxt) throws IOException {
                String text = p.getValueAsString();
                return (text == null || text.isBlank()) ? null : LocalDate.parse(text.trim());
            }
        });

        timeModule.addSerializer(LocalTime.class, new JsonSerializer<>() {
            @Override
            public void serialize(LocalTime value, JsonGenerator gen, SerializerProvider serializers) throws IOException {
                gen.writeString(value.toString());
            }
        });
        timeModule.addDeserializer(LocalTime.class, new JsonDeserializer<>() {
            @Override
            public LocalTime deserialize(JsonParser p, DeserializationContext ctxt) throws IOException {
                String text = p.getValueAsString();
                return (text == null || text.isBlank()) ? null : LocalTime.parse(text.trim());
            }
        });

        timeModule.setDeserializerModifier(new BeanDeserializerModifier() {
            @Override
            public JsonDeserializer<?> modifyCollectionDeserializer(
                    DeserializationConfig config,
                    CollectionType type,
                    BeanDescription beanDesc,
                    JsonDeserializer<?> deserializer) {
                if (type.getContentType() != null
                        && BranchRoomTransitionRuleVO.class.equals(type.getContentType().getRawClass())) {
                    return new JsonDeserializer<List<BranchRoomTransitionRuleVO>>() {
                        @Override
                        public List<BranchRoomTransitionRuleVO> deserialize(JsonParser p, DeserializationContext ctxt) throws IOException {
                            JsonNode node = p.getCodec().readTree(p);
                            List<BranchRoomTransitionRuleVO> result = new ArrayList<>();
                            if (node == null || node.isNull()) {
                                return result;
                            }
                            if (node.isArray()) {
                                for (JsonNode item : node) {
                                    if (item != null && !item.isNull()) {
                                        result.add(p.getCodec().treeToValue(item, BranchRoomTransitionRuleVO.class));
                                    }
                                }
                                return result;
                            }
                            if (node.isObject()) {
                                if (node.isEmpty()) {
                                    return result;
                                }
                                JsonNode rulesNode = node.get("rules");
                                if (rulesNode != null && rulesNode.isArray()) {
                                    for (JsonNode item : rulesNode) {
                                        if (item != null && !item.isNull()) {
                                            result.add(p.getCodec().treeToValue(item, BranchRoomTransitionRuleVO.class));
                                        }
                                    }
                                    return result;
                                }
                                result.add(p.getCodec().treeToValue(node, BranchRoomTransitionRuleVO.class));
                                return result;
                            }
                            return result;
                        }
                    };
                }
                return deserializer;
            }
        });

        mapper.registerModule(timeModule);
        mapper.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
        mapper.configure(MapperFeature.USE_GETTERS_AS_SETTERS, false);
        JacksonJsonFormatMapper formatMapper = new JacksonJsonFormatMapper(mapper);
        return hibernateProperties -> hibernateProperties.put(AvailableSettings.JSON_FORMAT_MAPPER, formatMapper);
    }
}
