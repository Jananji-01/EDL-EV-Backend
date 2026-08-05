package com.example.EVProject.controllers;

import com.example.EVProject.dto.ChargingStationDTO;
import com.example.EVProject.dto.ChargingStationStatusUpdate;
import com.example.EVProject.dto.ChargingSessionDTO;
import com.example.EVProject.dto.MeterValueRequest;
import com.example.EVProject.model.IdTagInfo;
import com.example.EVProject.model.OcppMessageLog;
import com.example.EVProject.model.SmartPlug;
import com.example.EVProject.model.EvOwner;
import com.example.EVProject.repositories.IdTagInfoRepository;
import com.example.EVProject.repositories.OcppMessageLogRepository;
import com.example.EVProject.repositories.SmartPlugRepository;
import com.example.EVProject.repositories.EvOwnerRepository;
import com.example.EVProject.services.ChargingSessionService;
import com.example.EVProject.services.ChargingStationService;
import com.example.EVProject.services.MeterValueService;
import com.example.EVProject.services.BillingService;
import com.example.EVProject.services.OcppActionService;
import com.example.EVProject.utils.IdDeviceValidator;
import com.example.EVProject.utils.OcppMessageParser;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.Random;
import java.util.ArrayList;


@RestController
@RequestMapping("/api/charging-stations")
@CrossOrigin(origins = "*", allowedHeaders = "*")
public class ChargingStationController {

    @Autowired
    private ChargingStationService service;

    @Autowired
    private IdDeviceValidator idDeviceValidator;

    @Autowired
    private OcppMessageLogRepository messageLogRepo;

    @Autowired
    private SmartPlugRepository smartPlugRepository;

    @Autowired
    private IdTagInfoRepository idTagInfoRepository;

    @Autowired
    private ChargingSessionService chargingSessionService;

    @Autowired
    private MeterValueService meterValueService;

    @Autowired
    private BillingService billingService;

    @Autowired
    private EvOwnerRepository evOwnerRepository;

    @Autowired
    private OcppActionService ocppActionService;

    @GetMapping
    public List<ChargingStationDTO> getAllStations() {
        return service.getAllStations();
    }

    @GetMapping("/{id}")
    public ChargingStationDTO getStationById(@PathVariable Integer id) {
        return service.getStationById(id);
    }

    @PostMapping
    public ChargingStationDTO saveStation(@RequestBody ChargingStationDTO dto) {
        return service.saveStation(dto);
    }

    @DeleteMapping("/{id}")
    public void deleteStation(@PathVariable Integer id) {
        service.deleteStation(id);
    }

    @PostMapping(value = "/status", consumes = MediaType.ALL_VALUE)
    public ResponseEntity<?> updateChargingStationStatus(
            @RequestBody String rawBody,
            @RequestHeader(value = "USER", required = false) String user,
            @RequestHeader(value = "DIGEST", required = false) String digest,
            @RequestHeader(value = "IdDevice", required = false) String idDevice) {

        LocalDateTime receivedTime = LocalDateTime.now(ZoneOffset.UTC);
        OcppMessageLog logEntry = new OcppMessageLog();
        ObjectMapper objectMapper = new ObjectMapper();

        try {
            if ((user != null || digest != null) && (!"test".equals(user) || !"test123".equals(digest))) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("error", "AUTHENTICATION_FAILURE"));
            }
            if (idDevice != null && !idDevice.isBlank()) {
                idDeviceValidator.validate(idDevice);
                logEntry.setIdDevice(idDevice);
            }

            JsonNode root = objectMapper.readTree(rawBody);
            if (root.isArray()) {
                var parsed = OcppMessageParser.parse(rawBody);
                if (!"StatusNotification".equalsIgnoreCase(parsed.action())) {
                    return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("error", "Invalid action type"));
                }
                var payload = parsed.payload();
                Integer connectorId = requiredInt(payload, "connectorId", "stationId", "id");
                String errorCode = optionalText(payload, "errorCode", "NoError");
                String status = requiredText(payload, "status");
                LocalDateTime timestamp = parseTimestamp(optionalText(payload, "timestamp", null));

                if (idDevice == null || idDevice.isBlank()) {
                    logEntry.setIdDevice("UNKNOWN");
                }
                logEntry.setMessageId(parsed.messageId());
                logEntry.setAction(parsed.action());
                logEntry.setMessageTypeId(parsed.messageTypeId());
                logEntry.setPayload(payload.toString());
                logEntry.setReceivedAt(receivedTime);

                Integer statusCode = mapStatusStringToCode(status);
                service.updateChargingStationStatus(connectorId, statusCode, errorCode, timestamp);

                Object[] ocppResponse = new Object[]{3, parsed.messageId(), new HashMap<>()};
                logEntry.setResponse(objectMapper.writeValueAsString(ocppResponse));
                logEntry.setRespondedAt(LocalDateTime.now(ZoneOffset.UTC));
                messageLogRepo.save(logEntry);

                return ResponseEntity.ok(ocppResponse);
            }

            JsonNode payload = root.has("statusNotification") ? root.get("statusNotification") : root;
            Integer connectorId = firstInt(root, payload, "connectorId", "stationId", "id");
            String errorCode = firstText(root, payload, "errorCode", "NoError");
            String status = firstText(root, payload, "status", null);
            LocalDateTime timestamp = parseTimestamp(firstText(root, payload, "timestamp", null));

            if (idDevice == null || idDevice.isBlank()) {
                logEntry.setIdDevice("UNKNOWN");
            }
            logEntry.setMessageId(optionalText(root, "messageId", null));
            logEntry.setAction(optionalText(root, "action", "StatusNotification"));
            logEntry.setMessageTypeId(root.path("messageTypeId").asInt(2));
            logEntry.setPayload(payload.toString());
            logEntry.setReceivedAt(receivedTime);

            Integer statusCode = mapStatusStringToCode(status);
            service.updateChargingStationStatus(connectorId, statusCode, errorCode, timestamp);

            Map<String, Object> response = Map.of("status", "Accepted");
            logEntry.setResponse(objectMapper.writeValueAsString(response));
            logEntry.setRespondedAt(LocalDateTime.now(ZoneOffset.UTC));
            messageLogRepo.save(logEntry);

            return ResponseEntity.ok(response);
        } catch (IllegalArgumentException | EntityNotFoundException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            e.printStackTrace();
            logEntry.setResponse("{\"error\": \"" + e.getMessage() + "\"}");
            logEntry.setRespondedAt(LocalDateTime.now(ZoneOffset.UTC));
            messageLogRepo.save(logEntry);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of("error", "INTERNAL_SERVER_ERROR"));
        }
    }

    private Integer requiredInt(JsonNode node, String... fieldNames) {
        for (String fieldName : fieldNames) {
            JsonNode value = node.path(fieldName);
            if (!value.isMissingNode() && !value.isNull()) {
                return value.asInt();
            }
        }
        throw new IllegalArgumentException("Missing station id");
    }

    private String requiredText(JsonNode node, String fieldName) {
        String value = optionalText(node, fieldName, null);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Missing " + fieldName);
        }
        return value;
    }

    private String optionalText(JsonNode node, String fieldName, String defaultValue) {
        JsonNode value = node.path(fieldName);
        if (value.isMissingNode() || value.isNull()) {
            return defaultValue;
        }
        String text = value.asText();
        return text == null || text.isBlank() ? defaultValue : text;
    }

    private Integer firstInt(JsonNode root, JsonNode payload, String... fieldNames) {
        for (String fieldName : fieldNames) {
            JsonNode value = payload.path(fieldName);
            if (!value.isMissingNode() && !value.isNull()) {
                return value.asInt();
            }
            value = root.path(fieldName);
            if (!value.isMissingNode() && !value.isNull()) {
                return value.asInt();
            }
        }
        throw new IllegalArgumentException("Missing station id");
    }

    private String firstText(JsonNode root, JsonNode payload, String fieldName, String defaultValue) {
        String value = optionalText(payload, fieldName, null);
        return value != null ? value : optionalText(root, fieldName, defaultValue);
    }

    private LocalDateTime parseTimestamp(String timestamp) {
        if (timestamp == null || timestamp.isBlank()) {
            return LocalDateTime.now(ZoneOffset.UTC);
        }
        try {
            return OffsetDateTime.parse(timestamp).toLocalDateTime();
        } catch (Exception ignored) {
            return LocalDateTime.parse(timestamp.replace("Z", ""));
        }
    }

    @PostMapping("/heartbeat")
    public ResponseEntity<?> handleHeartbeat(
            @RequestBody String rawBody,
            @RequestHeader(value = "IdDevice", required = false) String idDevice) {

        LocalDateTime receivedTime = LocalDateTime.now(ZoneOffset.UTC).plusHours(5).plusMinutes(30);
        try {
            idDeviceValidator.validate(idDevice);
            var parsed = OcppMessageParser.parse(rawBody);
            if (parsed.messageTypeId() != 2 || !"Heartbeat".equalsIgnoreCase(parsed.action())) {
                return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                        .body(Map.of("error", "Invalid message type or action. Expected Heartbeat CALL"));
            }

            ObjectNode payloadNode = ocppActionService.handleHeartbeat();
            Map<String, Object> payload = Map.of("currentTime", payloadNode.get("currentTime").asText());
            Object[] ocppResponse = new Object[]{3, parsed.messageId(), payload};

            if (messageLogRepo != null) {
                OcppMessageLog log = new OcppMessageLog();
                log.setIdDevice(idDevice);
                log.setMessageId(parsed.messageId());
                log.setAction(parsed.action());
                log.setMessageTypeId(parsed.messageTypeId());
                log.setPayload(parsed.payload().toString());
                log.setResponse(new ObjectMapper().writeValueAsString(ocppResponse));
                log.setReceivedAt(receivedTime);
                log.setRespondedAt(LocalDateTime.now(ZoneOffset.UTC));
                messageLogRepo.save(log);
            }
            return ResponseEntity.ok(ocppResponse);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            e.printStackTrace();
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "INTERNAL_SERVER_ERROR"));
        }
    }

@PostMapping("/authorize")
public ResponseEntity<?> handleAuthorize(
        @RequestBody String rawBody,
        @RequestHeader("IdDevice") String headerIdDevice) {

    LocalDateTime receivedTime = LocalDateTime.now(ZoneOffset.UTC);

    try {
        // Parse OCPP message
        var parsed = OcppMessageParser.parse(rawBody);

        // Get ALL EV owners with idTag
        List<EvOwner> allEvOwners = evOwnerRepository.findAll();
        List<EvOwner> evOwnersWithIdTag = new ArrayList<>();
        
        for (EvOwner owner : allEvOwners) {
            if (owner.getIdTag() != null && !owner.getIdTag().isEmpty()) {
                evOwnersWithIdTag.add(owner);
            }
        }

        if (evOwnersWithIdTag.isEmpty()) {
            System.out.println("❌ No EV owner with valid idTag found");
            Object[] errorResponse = new Object[]{
                3, parsed.messageId(),
                Map.of("idTagInfo", Map.of("status", "Invalid", "message", "No EV owners registered"))
            };
            return ResponseEntity.ok(errorResponse);
        }

        // Get random EV owner
        Random random = new Random();
        EvOwner randomOwner = evOwnersWithIdTag.get(random.nextInt(evOwnersWithIdTag.size()));
        String idTag = randomOwner.getIdTag();

        System.out.println("✅ Selected EV Owner: " + randomOwner.getUsername() + " with ID_TAG: " + idTag);

        // ✅ CRITICAL: Check if idTag exists in ID_TAG_INFO, if not, create it
        List<IdTagInfo> existingTags = idTagInfoRepository.findByIdTag(idTag);
        Optional<IdTagInfo> existingTagOpt = existingTags.isEmpty()
                ? Optional.empty()
                : Optional.of(existingTags.get(0));
        IdTagInfo tagInfo;
        LocalDateTime expiryDate;
        String status;

        if (existingTagOpt.isPresent()) {
            tagInfo = existingTagOpt.get();
            expiryDate = tagInfo.getExpiryDate();
            status = tagInfo.getStatus();
            System.out.println("✅ Found existing ID_TAG_INFO - Expiry: " + expiryDate + ", Status: " + status);
        } else {
            // ✅ Create new ID_TAG_INFO entry
            expiryDate = LocalDateTime.now().plusYears(1);
            status = "Accepted";

            tagInfo = new IdTagInfo();
            tagInfo.setIdTag(idTag);
            tagInfo.setIdDevice(headerIdDevice);
            tagInfo.setStatus("Accepted");
            tagInfo.setExpiryDate(expiryDate);
            tagInfo.setCreatedAt(LocalDateTime.now(ZoneOffset.UTC));
            idTagInfoRepository.save(tagInfo);

            System.out.println("✅ Created new ID_TAG_INFO for idTag: " + idTag);
        }

        // Build response
        Map<String, Object> idTagInfoResponse = new HashMap<>();
        idTagInfoResponse.put("status", "Accepted");
        idTagInfoResponse.put("IdTag", idTag);
        idTagInfoResponse.put("expiryDate", expiryDate.toString() + "Z");

        Object[] ocppResponse = new Object[]{
            3,
            parsed.messageId(),
            Map.of("idTagInfo", idTagInfoResponse)
        };

        System.out.println("✅ Returning response with ID_TAG: " + idTag);

        return ResponseEntity.ok(ocppResponse);

    } catch (Exception e) {
        e.printStackTrace();
        Object[] errorResponse = new Object[]{
            3,
            "AUTH-REQ-FAILED",
            Map.of("idTagInfo", Map.of("status", "Invalid", "message", e.getMessage()))
        };
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(errorResponse);
    }
}


    @PostMapping("/startTransaction")
    @Transactional
    public ResponseEntity<?> handleStartTransaction(
            @RequestBody String rawBody,
            @RequestHeader("IdDevice") String headerIdDevice) {

        LocalDateTime receivedAt = LocalDateTime.now(ZoneOffset.UTC);
        try {
            var parsed = OcppMessageParser.parse(rawBody);
            if (parsed.messageTypeId() != 2 || !"StartTransaction".equalsIgnoreCase(parsed.action())) {
                return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                        .body(Map.of("error", "Invalid message type or action. Expected StartTransaction"));
            }

            ObjectNode responsePayload = ocppActionService.handleStartTransaction(headerIdDevice, parsed.messageId(), parsed.payload());
            Object[] ocppResponse = new Object[]{3, parsed.messageId(), responsePayload};

            OcppMessageLog log = new OcppMessageLog();
            log.setIdDevice(headerIdDevice);
            log.setMessageId(parsed.messageId());
            log.setAction(parsed.action());
            log.setMessageTypeId(parsed.messageTypeId());
            log.setPayload(parsed.payload().toString());
            log.setResponse(new ObjectMapper().writeValueAsString(ocppResponse));
            log.setReceivedAt(receivedAt);
            log.setRespondedAt(LocalDateTime.now(ZoneOffset.UTC));
            messageLogRepo.save(log);

            return ResponseEntity.ok(ocppResponse);
        } catch (Exception e) {
            e.printStackTrace();
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "INTERNAL_SERVER_ERROR", "message", e.getMessage()));
        }
    }

    private Integer mapStatusStringToCode(String status) {
        return switch (status) {
            case "Available" -> 3;
            case "Preparing" -> 2;
            case "Charging" -> 3;
            case "Finishing" -> 4;
            case "Unavailable" -> 5;
            default -> throw new IllegalArgumentException("Unknown status: " + status);
        };
    }

    private String generateIdTag(String baseValue) {
        try {
            java.security.MessageDigest digest = java.security.MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest((baseValue + System.currentTimeMillis()).getBytes());
            String hex = java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(hash);
            return "IDT-" + hex.substring(0, 8).toUpperCase();
        } catch (Exception e) {
            throw new RuntimeException("Error generating IdTag", e);
        }
    }

    @PostMapping("/stopTransaction")
    public ResponseEntity<?> handleStopTransaction(
            @RequestBody String rawBody,
            @RequestHeader(value = "IdDevice", required = false) String idDevice) {

    LocalDateTime receivedAt = LocalDateTime.now();

    try {
        var parsed = OcppMessageParser.parse(rawBody);
        if (parsed.messageTypeId() != 2 || !"StopTransaction".equalsIgnoreCase(parsed.action())) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(Map.of("error", "Invalid message type or action. Expected StopTransaction"));
        }

        var payload = parsed.payload();
        Integer transactionId = payload.has("transactionId") ? payload.get("transactionId").asInt() : null;
        Long meterStop = payload.has("meterStop") ? payload.get("meterStop").asLong() : null;
        String timestamp = payload.has("timestamp") ? payload.get("timestamp").asText() : null;
        String idTag = payload.has("idTag") ? payload.get("idTag").asText() : null;

        if (transactionId == null) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(Map.of("error", "Missing transactionId in payload"));
        }

        // ✅ Check session existence
        if ((idDevice == null || idDevice.isBlank()) && idTag != null && !idTag.isBlank()) {
            List<IdTagInfo> tags = idTagInfoRepository.findByIdTag(idTag);
            if (!tags.isEmpty()) {
                idDevice = tags.get(0).getIdDevice();
            }
        }

        if (idDevice == null || idDevice.isBlank()) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(Map.of("error", "IdDevice header is required when idTag cannot resolve a device"));
        }

        idDeviceValidator.validate(idDevice);
        var sessionOpt = chargingSessionService.getSessionById(transactionId);
        if (sessionOpt == null || sessionOpt.getSessionId() == null) {
            Map<String, Object> idTagInfo = Map.of("status", "Invalid");
            Object[] ocppResponse = new Object[]{3, parsed.messageId(), Map.of("idTagInfo", idTagInfo)};

            OcppMessageLog log = new OcppMessageLog();
            log.setIdDevice(idDevice);
            log.setMessageId(parsed.messageId());
            log.setAction(parsed.action());
            log.setMessageTypeId(parsed.messageTypeId());
            log.setPayload(payload.toString());
            log.setResponse(new ObjectMapper().writeValueAsString(ocppResponse));
            log.setReceivedAt(receivedAt);
            log.setRespondedAt(LocalDateTime.now(ZoneOffset.UTC));
            messageLogRepo.save(log);

            return ResponseEntity.ok(ocppResponse);
        }

        // ✅ Validate IdTag belongs to same IdDevice if provided
        if (idTag != null && !idTag.isEmpty()) {
            // ✅ FIX: Use List instead of Optional
            List<IdTagInfo> tags = idTagInfoRepository.findByIdTagAndIdDevice(idTag, idDevice);

            if (tags.isEmpty()) {
                Map<String, Object> idTagInfo = Map.of("status", "Invalid");
                Object[] ocppResponse = new Object[]{3, parsed.messageId(), Map.of("idTagInfo", idTagInfo)};

                OcppMessageLog log = new OcppMessageLog();
                log.setIdDevice(idDevice);
                log.setMessageId(parsed.messageId());
                log.setAction(parsed.action());
                log.setMessageTypeId(parsed.messageTypeId());
                log.setPayload(payload.toString());
                log.setResponse(new ObjectMapper().writeValueAsString(ocppResponse));
                log.setReceivedAt(receivedAt);
                log.setRespondedAt(LocalDateTime.now(ZoneOffset.UTC));
                messageLogRepo.save(log);

                return ResponseEntity.ok(ocppResponse);
            }

            // Get the first tag (or most recent - you can sort by createdAt desc)
            IdTagInfo tag = tags.get(0);

            if (!"Accepted".equalsIgnoreCase(tag.getStatus())) {
                Map<String, Object> idTagInfo = Map.of("status", tag.getStatus());
                Object[] ocppResponse = new Object[]{3, parsed.messageId(), Map.of("idTagInfo", idTagInfo)};

                OcppMessageLog log = new OcppMessageLog();
                log.setIdDevice(idDevice);
                log.setMessageId(parsed.messageId());
                log.setAction(parsed.action());
                log.setMessageTypeId(parsed.messageTypeId());
                log.setPayload(payload.toString());
                log.setResponse(new ObjectMapper().writeValueAsString(ocppResponse));
                log.setReceivedAt(receivedAt);
                log.setRespondedAt(LocalDateTime.now(ZoneOffset.UTC));
                messageLogRepo.save(log);

                return ResponseEntity.ok(ocppResponse);
            }

            if (tag.getExpiryDate() != null && tag.getExpiryDate().isBefore(LocalDateTime.now())) {
                Map<String, Object> idTagInfo = Map.of("status", "Expired");
                Object[] ocppResponse = new Object[]{3, parsed.messageId(), Map.of("idTagInfo", idTagInfo)};

                OcppMessageLog log = new OcppMessageLog();
                log.setIdDevice(idDevice);
                log.setMessageId(parsed.messageId());
                log.setAction(parsed.action());
                log.setMessageTypeId(parsed.messageTypeId());
                log.setPayload(payload.toString());
                log.setResponse(new ObjectMapper().writeValueAsString(ocppResponse));
                log.setReceivedAt(receivedAt);
                log.setRespondedAt(LocalDateTime.now(ZoneOffset.UTC));
                messageLogRepo.save(log);

                return ResponseEntity.ok(ocppResponse);
            }
        }

        // ✅ Save meter values if present
        if (payload.has("transactionData")) {
            MeterValueRequest meterRequest = new MeterValueRequest();
            meterRequest.setConnectorId(1);
            meterRequest.setTransactionId(transactionId);

            var readings = new java.util.ArrayList<MeterValueRequest.MeterReading>();
            payload.get("transactionData").forEach(node -> {
                MeterValueRequest.MeterReading reading = new MeterValueRequest.MeterReading();
                reading.setTimestamp(node.get("timestamp").asText());
                var samples = new java.util.ArrayList<MeterValueRequest.SampleReading>();
                node.get("sampledValue").forEach(sv -> {
                    MeterValueRequest.SampleReading sr = new MeterValueRequest.SampleReading();
                    sr.setValue(sv.get("value").asText());
                    sr.setMeasurand(sv.has("measurand") ? sv.get("measurand").asText() : "Energy.Active.Import.Register");
                    samples.add(sr);
                });
                reading.setSampledValue(samples);
                readings.add(reading);
            });
            meterRequest.setMeterValue(readings);
            meterValueService.saveMeterValues(meterRequest);
        }

        // ✅ Update session end info
        chargingSessionService.endChargingSession(transactionId, meterStop, timestamp);

        System.out.println("✅ Session " + transactionId + " ended. Total consumption: " +
                        (meterStop != null ? meterStop + " kWh" : "N/A"));

        // Asynchronously call billing API
        final Integer finalTransactionId = transactionId;
        CompletableFuture.runAsync(() -> {
            try {
                System.out.println("🔥🔥🔥 TRIGGERING BILLING for transaction: " + finalTransactionId);
                Map<String, Object> billingResult = billingService.sendChargingDataToBilling(finalTransactionId);
                System.out.println("📡 Billing API call result: " + billingResult);
            } catch (Exception e) {
                System.err.println("❌ Failed to call billing API for transaction " + finalTransactionId + ": " + e.getMessage());
                e.printStackTrace();
            }
        });

        // ✅ Build OCPP response
        Map<String, Object> idTagInfo = Map.of("status", "Accepted");
        Object[] ocppResponse = new Object[]{
                3,
                parsed.messageId(),
                Map.of("idTagInfo", idTagInfo)
        };

        // ✅ Create and save log
        OcppMessageLog log = new OcppMessageLog();
        log.setIdDevice(idDevice);
        log.setMessageId(parsed.messageId());
        log.setAction(parsed.action());
        log.setMessageTypeId(parsed.messageTypeId());
        log.setPayload(payload.toString());
        log.setResponse(new ObjectMapper().writeValueAsString(ocppResponse));
        log.setReceivedAt(receivedAt);
        log.setRespondedAt(LocalDateTime.now(ZoneOffset.UTC));
        messageLogRepo.save(log);

        return ResponseEntity.ok(ocppResponse);

    } catch (IllegalArgumentException e) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(Map.of("error", e.getMessage()));
    } catch (Exception e) {
        e.printStackTrace();

        try {
            var parsed = OcppMessageParser.parse(rawBody);
            OcppMessageLog log = new OcppMessageLog();
            log.setIdDevice(idDevice);
            log.setMessageId(parsed.messageId());
            log.setAction(parsed.action());
            log.setMessageTypeId(parsed.messageTypeId());
            log.setPayload(parsed.payload().toString());
            log.setResponse("{\"error\": \"" + e.getMessage() + "\"}");
            log.setReceivedAt(receivedAt);
            log.setRespondedAt(LocalDateTime.now(ZoneOffset.UTC));
            messageLogRepo.save(log);
            System.out.println("⚠️ StopTransaction error logged: " + e.getMessage());
        } catch (Exception logEx) {
            System.err.println("Failed to save error log: " + logEx.getMessage());
        }

        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(Map.of("error", "INTERNAL_SERVER_ERROR", "message", e.getMessage()));
    }
}

    @PostMapping({"/bootNotification", "/boot-notification"})
    public ResponseEntity<?> handleBootNotification(
            @RequestBody String rawBody,
            @RequestHeader(value = "IdDevice", required = false) String headerIdDevice) {

        LocalDateTime receivedAt = LocalDateTime.now(ZoneOffset.UTC);
        try {
            var parsed = OcppMessageParser.parse(rawBody);
            if (parsed.messageTypeId() != 2 || !"BootNotification".equalsIgnoreCase(parsed.action())) {
                return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                        .body(Map.of("error", "Invalid message type or action. Expected BootNotification"));
            }

            var payload = parsed.payload();
            String meterSerialNumber = payload.has("meterSerialNumber") ? payload.get("meterSerialNumber").asText() : null;

            if (headerIdDevice == null || headerIdDevice.isBlank()) {
                headerIdDevice = parsed.messageId();
            }

            ObjectNode responsePayload = ocppActionService.handleBootNotification(headerIdDevice, payload);
            Object[] ocppResponse = new Object[]{3, parsed.messageId(), responsePayload};

            OcppMessageLog log = new OcppMessageLog();
            log.setIdDevice(headerIdDevice);
            log.setMessageId(parsed.messageId());
            log.setAction(parsed.action());
            log.setMessageTypeId(parsed.messageTypeId());
            log.setPayload(payload.toString());
            log.setResponse(new ObjectMapper().writeValueAsString(ocppResponse));
            log.setReceivedAt(receivedAt);
            log.setRespondedAt(LocalDateTime.now(ZoneOffset.UTC));
            messageLogRepo.save(log);

            return ResponseEntity.ok(ocppResponse);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            e.printStackTrace();
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "INTERNAL_SERVER_ERROR", "message", e.getMessage()));
        }
    }
}


