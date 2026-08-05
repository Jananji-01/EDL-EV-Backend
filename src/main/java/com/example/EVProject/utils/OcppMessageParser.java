package com.example.EVProject.utils;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

public class OcppMessageParser {

    public static ParsedOcppMessage parse(String rawJson) throws Exception {
        ObjectMapper mapper = new ObjectMapper();
        JsonNode root = mapper.readTree(rawJson);

        if (!root.isArray()) {
            throw new IllegalArgumentException("OCPP message must be a JSON array");
        }

        if (root.size() == 4) {
            int messageTypeId = root.get(0).asInt();
            String messageId = root.get(1).asText();
            String action = root.get(2).asText();
            JsonNode payload = root.get(3);
            return new ParsedOcppMessage(messageTypeId, messageId, action, payload);
        }

        if (root.size() == 3) {
            // Some boot notification clients send a compact frame shaped as:
            // [deviceId, action, payload]
            String messageId = root.get(0).asText();
            String action = root.get(1).asText();
            JsonNode payload = root.get(2);
            return new ParsedOcppMessage(2, messageId, action, payload);
        }

        throw new IllegalArgumentException("Unsupported OCPP message frame length: " + root.size());
    }

    public record ParsedOcppMessage(int messageTypeId, String messageId, String action, JsonNode payload) {
    // empty
    }
}
