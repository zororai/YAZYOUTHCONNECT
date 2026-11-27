package com.yaz.youthconnect.common;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

/**
 * Stores a Django JSONField (e.g. Service.services, MedicationReminder.preferred_schedules)
 * as JSON text. Works with MySQL's native JSON column and with plain TEXT.
 */
@Converter
public class JsonColumnConverter implements AttributeConverter<Object, String> {

    private static final ObjectMapper MAPPER = JsonMapper.builder().build();

    @Override
    public String convertToDatabaseColumn(Object attribute) {
        try {
            return MAPPER.writeValueAsString(attribute == null ? java.util.List.of() : attribute);
        } catch (Exception e) {
            throw new IllegalArgumentException("Value is not JSON serializable", e);
        }
    }

    @Override
    public Object convertToEntityAttribute(String dbData) {
        if (dbData == null || dbData.isBlank()) {
            return new java.util.ArrayList<>();
        }
        try {
            return MAPPER.readValue(dbData, Object.class);
        } catch (Exception e) {
            return dbData;
        }
    }
}
