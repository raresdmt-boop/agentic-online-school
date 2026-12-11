package ro.mycode.onlineschool.support;

import org.springframework.http.MediaType;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;

public final class AuthSupport {

    public static final String ADMIN_EMAIL = "admin@school.test";
    public static final String TEACHER_EMAIL = "prof@school.test";
    public static final String OTHER_TEACHER_EMAIL = "prof2@school.test";
    public static final String THIRD_TEACHER_EMAIL = "prof3@school.test";
    public static final String STUDENT_EMAIL = "student@school.test";
    public static final String OTHER_STUDENT_EMAIL = "student2@school.test";
    public static final String PASSWORD = "test-password-123";

    public String adminToken() {
        return token(ADMIN_EMAIL, PASSWORD);
    }

    public String teacherToken() {
        return token(TEACHER_EMAIL, PASSWORD);
    }

    public String otherTeacherToken() {
        return token(OTHER_TEACHER_EMAIL, PASSWORD);
    }

    public String thirdTeacherToken() {
        return token(THIRD_TEACHER_EMAIL, PASSWORD);
    }

    public String studentToken() {
        return token(STUDENT_EMAIL, PASSWORD);
    }

    public String otherStudentToken() {
        return token(OTHER_STUDENT_EMAIL, PASSWORD);
    }

    public String token(String email, String password) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "password");
        form.add("client_id", "online-school-cli");
        form.add("username", email);
        form.add("password", password);
        JsonNode response = RestClient.create().post()
                .uri(KeycloakTestContainer.issuerUri() + "/protocol/openid-connect/token")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form)
                .retrieve()
                .body(JsonNode.class);
        return response.path("access_token").asText();
    }

    public static String bearer(String token) {
        return "Bearer " + token;
    }
}
