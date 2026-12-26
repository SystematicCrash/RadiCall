package com.radicall.app.remote.probe;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.IOException;
import java.util.Map;

public class SignalingServerProberTest {

    private static final String VALID_OPENAPI_JSON = """
            {
              "openapi": "3.1.0",
              "paths": {
                "/health": {},
                "/openapi.json": {}
              },
              "components": {
                "schemas": {
                  "HealthResponse": {},
                  "SuccessAck": {},
                  "FailureAck": {},
                  "RegisterPayload": {},
                  "PublicUser": {},
                  "UsersUpdatePayload": {},
                  "MediaType": {},
                  "CallIdPayload": {},
                  "MakeCallPayload": {},
                  "MakeCallSuccessAck": {},
                  "IncomingCallPayload": {},
                  "CallEndReason": {},
                  "CallEndedPayload": {},
                  "SessionDescriptionPayload": {},
                  "IceCandidatePayload": {}
                }
              },
              "x-socket-io-events": {
                "connection": { "endpoint": "/socket.io" },
                "events": {
                  "ping_test": {},
                  "register": {},
                  "users_update": {},
                  "make_call": {},
                  "incoming_call": {},
                  "accept_call": {},
                  "call_accepted": {},
                  "reject_call": {},
                  "cancel_call": {},
                  "end_call": {},
                  "call_ended": {},
                  "offer": {},
                  "answer": {},
                  "ice_candidate": {}
                }
              }
            }
            """;

    @Test
    public void normalizeUrlConvertsWebSocketSchemesAndStripsTrailingSlash() {
        assertEquals(
                "https://signal.radicall.app:8443",
                SignalingServerProber.normalizeUrl("  wss://signal.radicall.app:8443/ ")
        );
        assertEquals(
                "http://192.168.1.10:3000",
                SignalingServerProber.normalizeUrl("ws://192.168.1.10:3000/")
        );
        assertThrows(
                ServerProbeException.class,
                () -> SignalingServerProber.normalizeUrl("ftp://example.com")
        );
        assertThrows(
                ServerProbeException.class,
                () -> SignalingServerProber.normalizeUrl("   ")
        );
    }

    @Test
    public void validateServerSucceedsForCompatibleRadiCallServer() {
        Map<String, String> responses = Map.of(
                "https://signal.radicall.app:8443/health", "{\"status\":\"OK\"}",
                "https://signal.radicall.app:8443/openapi.json", VALID_OPENAPI_JSON
        );
        var validator = new SignalingServerProber(url -> {
            String body = responses.get(url);
            if (body == null) throw new IOException("404");
            return body;
        });

        String normalizedUrl = validator.validateServer("wss://signal.radicall.app:8443/");
        assertEquals("https://signal.radicall.app:8443", normalizedUrl);
    }

    @Test
    public void validateServerRejectsIncompatibleOpenApiSpec() {
        String missingEventJson = VALID_OPENAPI_JSON.replace("\"ice_candidate\": {}", "\"other\": {}");
        var validator = new SignalingServerProber(url ->
                url.endsWith("/health") ? "{\"status\":\"OK\"}" : missingEventJson
        );

        var ex = assertThrows(
                ServerProbeException.class,
                () -> validator.validateServer("http://10.0.2.2:3000")
        );
        assertTrue(ex.getMessage() != null && ex.getMessage().contains("ice_candidate"));
    }

    @Test
    public void validateServerRejectsUnhealthyOrUnreachableServer() {
        var unhealthy = new SignalingServerProber(url -> "{\"status\":\"DOWN\"}");
        assertThrows(
                ServerProbeException.class,
                () -> unhealthy.validateServer("http://10.0.2.2:3000")
        );

        var unreachable = new SignalingServerProber(url -> {
            throw new IOException("Connection refused");
        });
        assertThrows(
                ServerProbeException.class,
                () -> unreachable.validateServer("http://10.0.2.2:3000")
        );
    }
}
