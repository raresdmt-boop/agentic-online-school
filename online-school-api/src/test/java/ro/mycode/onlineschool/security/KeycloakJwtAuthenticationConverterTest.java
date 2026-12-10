package ro.mycode.onlineschool.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import ro.mycode.onlineschool.users.model.Role;

@DisplayName("KeycloakJwtAuthenticationConverter")
class KeycloakJwtAuthenticationConverterTest {

    private final KeycloakJwtAuthenticationConverter converter = new KeycloakJwtAuthenticationConverter();

    private Jwt jwtWith(Map<String, Object> claims) {
        Jwt.Builder builder = Jwt.withTokenValue("unit-test")
                .header("alg", "none")
                .subject("account-1")
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(60));
        claims.forEach(builder::claim);
        return builder.build();
    }

    private Jwt jwtWithRoles(String... roles) {
        return jwtWith(Map.of("realm_access", Map.of("roles", List.of(roles))));
    }

    private List<String> authorities(Jwt jwt) {
        return converter.convert(jwt).getAuthorities().stream().map(GrantedAuthority::getAuthority).sorted().toList();
    }

    @Nested
    @DisplayName("role to permissions")
    class RolePermissions {

        @Test
        @DisplayName("STUDENT gets only enrollment permissions")
        void student() {
            assertThat(authorities(jwtWithRoles("STUDENT")))
                    .containsExactly("ENROLLMENT_CREATE", "ENROLLMENT_READ_OWN");
        }

        @Test
        @DisplayName("TEACHER gets own-course and teaching permissions, not the admin ones")
        void teacher() {
            assertThat(authorities(jwtWithRoles("TEACHER")))
                    .containsExactly("COURSE_WRITE_OWN", "ENROLLMENT_COMPLETE_TEACHING", "ENROLLMENT_READ_TEACHING");
        }

        @Test
        @DisplayName("ADMIN gets the admin permissions and nothing from STUDENT or TEACHER")
        void admin() {
            assertThat(authorities(jwtWithRoles("ADMIN")))
                    .containsExactly("COURSE_WRITE", "ENROLLMENT_READ_ALL", "TEACHER_WRITE");
        }

        @Test
        @DisplayName("several roles add their permissions without duplicates")
        void severalRoles() {
            assertThat(authorities(jwtWithRoles("STUDENT", "ADMIN")))
                    .containsExactly("COURSE_WRITE", "ENROLLMENT_CREATE", "ENROLLMENT_READ_ALL",
                            "ENROLLMENT_READ_OWN", "TEACHER_WRITE");
        }
    }

    @Nested
    @DisplayName("tokens without a school role")
    class NoRole {

        @Test
        @DisplayName("unknown realm roles are ignored")
        void unknownRoles() {
            assertThat(authorities(jwtWithRoles("offline_access", "uma_authorization"))).isEmpty();
        }

        @Test
        @DisplayName("a token without realm_access has no authorities")
        void noRealmAccess() {
            assertThat(authorities(jwtWith(Map.of("email", "a@school.test")))).isEmpty();
        }

        @Test
        @DisplayName("realm_access without a roles list has no authorities")
        void noRolesList() {
            assertThat(authorities(jwtWith(Map.of("realm_access", Map.of())))).isEmpty();
        }
    }

    @Test
    @DisplayName("the principal name is the subject")
    void principalIsSubject() {
        assertThat(converter.convert(jwtWithRoles("ADMIN")).getName()).isEqualTo("account-1");
    }

    @Test
    @DisplayName("KeycloakRoles lists only the roles the school defines")
    void keycloakRoles() {
        assertThat(KeycloakRoles.from(jwtWithRoles("TEACHER", "offline_access"))).containsExactly(Role.TEACHER);
    }
}
