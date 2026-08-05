package com.example.EVProject;

import com.example.EVProject.utils.OcppMessageParser;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class OcppMessageParserTest {

    @Test
    void parseBootNotificationSupportsCompactThreeFieldArray() throws Exception {
        String rawJson = "[\"CP-123-B00T-993\", \"BootNotification\", {\"chargePointModel\":\"SP-L1-V1\",\"chargePointVendor\":\"ACME-Energy\",\"firmwareVersion\":\"1.0.3\",\"meterSerialNumber\":\"SP-001\"}]";

        var parsed = OcppMessageParser.parse(rawJson);

        assertEquals(2, parsed.messageTypeId());
        assertEquals("BootNotification", parsed.action());
        assertEquals("SP-001", parsed.payload().path("meterSerialNumber").asText());
    }
}
