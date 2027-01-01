package pt.psoft.g1.psoftg1.readermanagement.model;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.AttributeConverter;

import java.util.List;

public class InterestListConverter implements AttributeConverter<List<String>, String> {
    private static final ObjectMapper JSON = new ObjectMapper();

    @Override
    public String convertToDatabaseColumn(List<String> interests) {
        try {
            return JSON.writeValueAsString(interests == null ? List.of() : interests);
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException("Invalid interest list", e);
        }
    }

    @Override
    public List<String> convertToEntityAttribute(String json) {
        try {
            return json == null ? List.of() : List.of(JSON.readValue(json, String[].class));
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException("Invalid interest list", e);
        }
    }
}
