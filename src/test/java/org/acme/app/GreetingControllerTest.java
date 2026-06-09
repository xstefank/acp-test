package org.acme.app;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import org.junit.jupiter.api.Test;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;

@QuarkusTest
class GreetingControllerTest {

    @Test
    void listIsEmptyInitially() {
        given()
            .when().get("/greetings")
            .then()
                .statusCode(200)
                .contentType(ContentType.JSON)
                .body("$", hasSize(0));
    }

    @Test
    void createAndRetrieveGreeting() {
        given()
            .contentType(ContentType.JSON)
            .body("""
                    {"message": "Hello Quarkus"}
                    """)
        .when().post("/greetings")
        .then()
            .statusCode(200)
            .body("id", notNullValue())
            .body("message", is("Hello Quarkus"));

        given()
            .when().get("/greetings")
            .then()
                .statusCode(200)
                .body("$", hasSize(greaterThanOrEqualTo(1)))
                .body("[0].message", is("Hello Quarkus"));
    }

    @Test
    void getByIdReturnsNotFoundForMissing() {
        given()
            .when().get("/greetings/9999")
            .then()
                .statusCode(404);
    }
}
