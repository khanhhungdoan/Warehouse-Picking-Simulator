package com.picksim.api;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.util.UUID;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Tests the whole application against a real PostgreSQL in Docker, including the security rules. */
@SpringBootTest(properties = {
        "picksim.users.admin-password=test-admin-password",
        "picksim.users.planner-password=test-planner-password"})
@AutoConfigureMockMvc
@Testcontainers
class ApiIntegrationTest {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18-alpine");

    private static final RequestPostProcessor ADMIN = httpBasic("admin", "test-admin-password");
    private static final RequestPostProcessor PLANNER = httpBasic("planner", "test-planner-password");

    @Autowired
    private MockMvc mvc;

    @Test
    void simulatesOrdersSentByTheCallerAndStoresTheResult() throws Exception {
        long warehouseId = createWarehouse();

        // 5 m across + 4 m in, 2 units x 5 s, then 9 m back = 28 s
        String response = send(post("/api/simulations").with(PLANNER), simulation(warehouseId, 1, 4, 2))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.makespanSeconds").value(28.0))
                .andExpect(jsonPath("$.totalDistanceMetres").value(18.0))
                .andExpect(jsonPath("$.createdBy").value("planner"))
                .andReturn().getResponse().getContentAsString();
        int id = JsonPath.read(response, "$.id");

        mvc.perform(get("/api/simulations/" + id).with(ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.warehouseId").value(warehouseId))
                .andExpect(jsonPath("$.makespanSeconds").value(28.0));
    }

    @Test
    void comparesAllStrategiesAndRepeatsTheSameResultForTheSameSeed() throws Exception {
        long warehouseId = createWarehouse();
        String body = comparison(warehouseId, 10, 5);

        String first = send(post("/api/comparisons").with(PLANNER), body)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$[*].strategy", contains("NEAREST_FIRST", "S_SHAPE", "TWO_OPT", "MIDPOINT", "S_SHAPE_TWO_OPT")))
                .andReturn().getResponse().getContentAsString();
        double throughput = JsonPath.read(first, "$[2].linesPerHour");

        send(post("/api/comparisons").with(PLANNER), body)
                .andExpect(jsonPath("$[2].linesPerHour").value(throughput));
        mvc.perform(get("/api/simulations").param("warehouseId", "" + warehouseId).with(PLANNER))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(10)));
    }

    @Test
    void plannersCannotSeeRunsThatAreNotTheirs() throws Exception {
        long warehouseId = createWarehouse();
        int adminRun = runSimulation(warehouseId, ADMIN);
        int plannerRun = runSimulation(warehouseId, PLANNER);

        // Not 403: the planner must not even learn that the run exists.
        mvc.perform(get("/api/simulations/" + adminRun).with(PLANNER)).andExpect(status().isNotFound());
        mvc.perform(get("/api/simulations").param("warehouseId", "" + warehouseId).with(PLANNER))
                .andExpect(jsonPath("$[*].id", contains(plannerRun)));

        mvc.perform(get("/api/simulations/" + plannerRun).with(ADMIN)).andExpect(status().isOk());
        mvc.perform(get("/api/simulations").param("warehouseId", "" + warehouseId).with(ADMIN))
                .andExpect(jsonPath("$[*].id", contains(plannerRun, adminRun)));
    }

    @Test
    void rejectsCallersWithoutValidCredentials() throws Exception {
        mvc.perform(get("/api/warehouses")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/warehouses").with(httpBasic("admin", "wrong"))).andExpect(status().isUnauthorized());
        send(post("/api/comparisons"), comparison(1, 10, 5)).andExpect(status().isUnauthorized());
    }

    @Test
    void blocksAnAddressAfterFiveWrongPasswordsEvenWithTheRightPassword() throws Exception {
        // Its own address, so the block does not affect the other tests (they use 127.0.0.1).
        RequestPostProcessor attacker = request -> {
            request.setRemoteAddr("192.0.2.10");
            return request;
        };
        for (int i = 0; i < 5; i++) {
            mvc.perform(get("/api/warehouses").with(attacker).with(httpBasic("admin", "guess-" + i)))
                    .andExpect(status().isUnauthorized());
        }

        mvc.perform(get("/api/warehouses").with(attacker).with(ADMIN))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string("Retry-After", "900"));
        mvc.perform(get("/api/warehouses").with(ADMIN)).andExpect(status().isOk());
    }

    @Test
    void plannerMayNotCreateWarehouses() throws Exception {
        send(post("/api/warehouses").with(PLANNER), warehouse("Planner's own", 4, 10))
                .andExpect(status().isForbidden());
    }

    @Test
    void endpointsWithoutARuleAreClosedEvenForAdmins() throws Exception {
        mvc.perform(delete("/api/warehouses/1").with(ADMIN)).andExpect(status().isForbidden());
    }

    @ParameterizedTest
    @CsvSource({"0,10,aisles", "51,10,aisles", "4,0,baysPerAisle", "4,101,baysPerAisle"})
    void rejectsWarehouseSizesOutsideTheLimits(int aisles, int bays, String field) throws Exception {
        send(post("/api/warehouses").with(ADMIN), warehouse("Bad size", aisles, bays))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", hasItem(containsString(field))));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{}",
            "not json",
            "{\"warehouseId\":1,\"strategy\":\"TELEPORT\",\"pickers\":1,\"orders\":[{\"lines\":[]}]}",
            "{\"warehouseId\":1,\"strategy\":\"S_SHAPE\",\"pickers\":1,\"orders\":[]}",
            "{\"warehouseId\":1,\"strategy\":\"S_SHAPE\",\"pickers\":1,\"orders\":[null]}",
            "{\"warehouseId\":1,\"strategy\":\"S_SHAPE\",\"pickers\":1,\"orders\":[{\"lines\":[]}]}"})
    void rejectsMalformedSimulations(String body) throws Exception {
        send(post("/api/simulations").with(PLANNER), body).andExpect(status().isBadRequest());
    }

    @Test
    void rejectsShelvesQuantitiesAndPickersThatMakeNoSense() throws Exception {
        long warehouseId = createWarehouse();
        send(post("/api/simulations").with(PLANNER), simulation(warehouseId, 4, 1, 1))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("no shelf")))
                .andExpect(jsonPath("$.detail", containsString("Aisles are numbered 0 to 3 and bays 1 to 10")));
        send(post("/api/simulations").with(PLANNER), simulation(warehouseId, 1, 1, 0))
                .andExpect(status().isBadRequest());
        send(post("/api/simulations").with(PLANNER),
                simulation(warehouseId, 1, 1, 1).replace("\"pickers\":1", "\"pickers\":51"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void rejectsComparisonsThatAreTooLargeOrImpossible() throws Exception {
        long warehouseId = createWarehouse();
        send(post("/api/comparisons").with(PLANNER), comparison(warehouseId, 501, 5))
                .andExpect(status().isBadRequest());
        // 4 x 10 shelves cannot provide 41 different items
        send(post("/api/comparisons").with(PLANNER), comparison(warehouseId, 10, 41))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("linesPerOrder")));
    }

    @Test
    void duplicateWarehouseNameIsAConflict() throws Exception {
        String body = warehouse("Same name", 4, 10);
        send(post("/api/warehouses").with(ADMIN), body).andExpect(status().isCreated());
        send(post("/api/warehouses").with(ADMIN), body).andExpect(status().isConflict());
    }

    @Test
    void unknownIdsAreNotFound() throws Exception {
        mvc.perform(get("/api/warehouses/999999").with(PLANNER)).andExpect(status().isNotFound());
        mvc.perform(get("/api/simulations/999999").with(PLANNER)).andExpect(status().isNotFound());
        send(post("/api/comparisons").with(PLANNER), comparison(999999, 10, 5)).andExpect(status().isNotFound());
    }

    private long createWarehouse() throws Exception {
        String response = send(post("/api/warehouses").with(ADMIN), warehouse("Test " + UUID.randomUUID(), 4, 10))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.<Integer>read(response, "$.id");
    }

    private int runSimulation(long warehouseId, RequestPostProcessor user) throws Exception {
        String response = send(post("/api/simulations").with(user), simulation(warehouseId, 1, 4, 1))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(response, "$.id");
    }

    private ResultActions send(MockHttpServletRequestBuilder request, String json) throws Exception {
        return mvc.perform(request.contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private static String warehouse(String name, int aisles, int bays) {
        return """
                {"name":"%s","aisles":%d,"baysPerAisle":%d,"aisleSpacingMetres":5,"baySpacingMetres":1}
                """.formatted(name, aisles, bays);
    }

    private static String simulation(long warehouseId, int aisle, int bay, int quantity) {
        return """
                {"warehouseId":%d,"strategy":"S_SHAPE","pickers":1,
                 "orders":[{"lines":[{"aisle":%d,"bay":%d,"quantity":%d}]}]}
                """.formatted(warehouseId, aisle, bay, quantity);
    }

    private static String comparison(long warehouseId, int orderCount, int linesPerOrder) {
        return """
                {"warehouseId":%d,"pickers":3,"seed":42,"orderCount":%d,"linesPerOrder":%d}
                """.formatted(warehouseId, orderCount, linesPerOrder);
    }
}
