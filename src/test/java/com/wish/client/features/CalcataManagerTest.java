package com.wish.client.features;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class CalcataManagerTest {

    @Test
    void mapWorkerErrorMessageDistinguishes503Causes() {
        assertEquals(
                "Hypixel API key is not configured on Wish Worker.",
                CalcataManager.mapWorkerErrorMessage(
                        503,
                        "{\"ok\":false,\"error\":\"Hypixel API key not configured on worker\"}",
                        "Sorakka"
                )
        );
        assertEquals(
                "Wish Worker Hypixel API key was rejected (expired or invalid).",
                CalcataManager.mapWorkerErrorMessage(
                        503,
                        "{\"ok\":false,\"error\":\"Worker Hypixel API key rejected\"}",
                        "Sorakka"
                )
        );
        assertEquals(
                "Worker auth secret not configured",
                CalcataManager.mapWorkerErrorMessage(
                        503,
                        "{\"ok\":false,\"error\":\"Worker auth secret not configured\"}",
                        "Sorakka"
                )
        );
        assertEquals(
                "Wish Worker is temporarily unavailable (HTTP 503).",
                CalcataManager.mapWorkerErrorMessage(503, "<html>503</html>", "Sorakka")
        );
    }

    @Test
    void mapWorkerErrorMessageHandles404AndSanitizesServerText() {
        assertEquals(
                "Wish Worker !calcata route is not deployed yet.",
                CalcataManager.mapWorkerErrorMessage(404, "{\"ok\":false,\"error\":\"Not found\"}", "Sorakka")
        );
        assertEquals(
                "No Catacombs profile found for Sorakka.",
                CalcataManager.mapWorkerErrorMessage(404, "{}", "Sorakka")
        );
        assertEquals(
                "Hypixel API returned HTTP 500",
                CalcataManager.mapWorkerErrorMessage(
                        502,
                        "{\"ok\":false,\"error\":\"§cHypixel API\\n returned HTTP 500§\"}",
                        "Sorakka"
                )
        );
        assertNull(CalcataManager.extractErrorMessage("{\"ok\":false,\"error\":\"§c  \\n\"}"));
    }
}
