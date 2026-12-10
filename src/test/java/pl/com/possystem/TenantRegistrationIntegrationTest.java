package pl.com.possystem;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import pl.com.possystem.domain.AccountStatus;
import pl.com.possystem.domain.UserRole;
import pl.com.possystem.entity.User;
import pl.com.possystem.repository.StoreRepository;
import pl.com.possystem.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.atLeastOnce;
import org.mockito.ArgumentCaptor;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class TenantRegistrationIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private StoreRepository storeRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @MockitoBean private JavaMailSender mailSender;

    @Test
    void signupReturnsStructuredBadRequestForInvalidFields() throws Exception {
        mockMvc.perform(post("/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "ownerFullName":"Invalid Owner",
                                  "ownerEmail":"not-an-email",
                                  "ownerPassword":"short",
                                  "storeBrand":" "
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Request validation failed"))
                .andExpect(jsonPath("$.errors.ownerEmail").exists())
                .andExpect(jsonPath("$.errors.ownerPassword").exists())
                .andExpect(jsonPath("$.errors.storeBrand").exists());
        assertEquals(0, userRepository.count());
        assertEquals(0, storeRepository.count());
    }

    @Test
    void signupCreatesPendingTenantAndStoreAdminUntilPlatformApproval() throws Exception {
        String response = mockMvc.perform(post("/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "ownerFullName":"Tenant Owner",
                                  "ownerEmail":"owner@example.test",
                                  "ownerPassword":"a-secure-test-password",
                                  "ownerPhone":"0610000000",
                                  "storeBrand":"New Test Store",
                                  "storeDescription":"Test tenant registration",
                                  "storeType":"Retail"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.storeStatus").value("PENDING"))
                .andExpect(jsonPath("$.user.role").value("ROLE_STORE_ADMIN"))
                .andReturn()
                .getResponse()
                .getContentAsString();

        assertEquals(true, JsonPath.read(response, "$.emailVerificationRequired"));
        assertNull(JsonPath.read(response, "$.jwt"));
        User owner = userRepository.findByEmail("owner@example.test");
        assertEquals(UserRole.ROLE_STORE_ADMIN, owner.getRole());
        assertEquals("New Test Store", owner.getStore().getBrand());
        assertEquals(owner.getId(), owner.getStore().getStoreAdmin().getId());
        assertFalse(owner.isEmailVerified());
        assertEquals(1, storeRepository.count());

        mockMvc.perform(post("/auth/signin")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"owner@example.test","password":"a-secure-test-password"}
                                """))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/auth/confirm-email")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"token":"%s"}
                                """.formatted(lastTokenSent())))
                .andExpect(status().isOk());
        assertTrue(userRepository.findByEmail("owner@example.test").isEmailVerified());

        String loginResponse = mockMvc.perform(post("/auth/signin")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"owner@example.test","password":"a-secure-test-password"}
                                """))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        String jwt = JsonPath.read(loginResponse, "$.jwt");

        mockMvc.perform(get("/api/products/{storeId}", owner.getStore().getId())
                        .header("Authorization", "Bearer " + jwt))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/store/admin")
                        .header("Authorization", "Bearer " + jwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING"));

        User platformAdmin = new User();
        platformAdmin.setFullName("Platform Administrator");
        platformAdmin.setEmail("platform-admin@example.test");
        platformAdmin.setPassword(passwordEncoder.encode("platform-admin-test-password"));
        platformAdmin.setRole(UserRole.ROLE_ADMIN);
        platformAdmin.setStatus(AccountStatus.ACTIVE);
        platformAdmin.setEmailVerified(true);
        platformAdmin = userRepository.saveAndFlush(platformAdmin);
        String adminLogin = mockMvc.perform(post("/auth/signin")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"platform-admin@example.test","password":"platform-admin-test-password"}
                                """))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        String adminJwt = JsonPath.read(adminLogin, "$.jwt");

        mockMvc.perform(put("/api/store/moderate/{id}", owner.getStore().getId())
                        .param("status", "ACTIVE")
                        .header("Authorization", "Bearer " + adminJwt))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/products/{storeId}", owner.getStore().getId())
                        .header("Authorization", "Bearer " + jwt))
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/store/moderate/{id}", owner.getStore().getId())
                        .param("status", "BLOCKED")
                        .header("Authorization", "Bearer " + adminJwt))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/products/{storeId}", owner.getStore().getId())
                        .header("Authorization", "Bearer " + jwt))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/store/moderate/{id}", owner.getStore().getId())
                        .param("status", "SUSPENDED")
                        .header("Authorization", "Bearer " + adminJwt))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/products/{storeId}", owner.getStore().getId())
                        .header("Authorization", "Bearer " + jwt))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/auth/signin")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"owner@example.test","password":"a-secure-test-password"}
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    void passwordResetUsesSingleUseTokenAndChangesPassword() throws Exception {
        mockMvc.perform(post("/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "ownerFullName":"Reset Owner",
                                  "ownerEmail":"reset-owner@example.test",
                                  "ownerPassword":"old-test-password",
                                  "storeBrand":"Reset Store"
                                }
                                """))
                .andExpect(status().isCreated());

        String verificationToken = lastTokenSent();
        mockMvc.perform(post("/auth/confirm-email")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"token":"%s"}
                                """.formatted(verificationToken)))
                .andExpect(status().isOk());

        String oldSessionResponse = mockMvc.perform(post("/auth/signin")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"reset-owner@example.test","password":"old-test-password"}
                                """))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        String oldJwt = JsonPath.read(oldSessionResponse, "$.jwt");

        mockMvc.perform(post("/auth/password-reset/request")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"reset-owner@example.test"}
                                """))
                .andExpect(status().isOk());
        String resetToken = lastTokenSent();

        mockMvc.perform(post("/auth/password-reset/confirm")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"token":"%s","newPassword":"new-test-password"}
                                """.formatted(resetToken)))
                .andExpect(status().isOk());
        mockMvc.perform(post("/auth/password-reset/confirm")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"token":"%s","newPassword":"another-test-password"}
                                """.formatted(resetToken)))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/store/admin")
                        .header("Authorization", "Bearer " + oldJwt))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/auth/signin")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"reset-owner@example.test","password":"old-test-password"}
                                """))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/auth/signin")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"reset-owner@example.test","password":"new-test-password"}
                                """))
                .andExpect(status().isOk());
    }

    @Test
    void signupRejectsDuplicateOwnerEmailWithoutCreatingAnotherTenant() throws Exception {
        String body = """
                {
                  "ownerFullName":"Unique Owner",
                  "ownerEmail":"unique-owner@example.test",
                  "ownerPassword":"a-secure-test-password",
                  "storeBrand":"Unique Store"
                }
                """;
        mockMvc.perform(post("/auth/signup").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/auth/signup").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isConflict());

        assertEquals(1, userRepository.count());
        assertEquals(1, storeRepository.count());
    }

    @Test
    void usersCanOnlyUpdateTheirOwnSafeProfileFields() throws Exception {
        String aliceJwt = registerAndSignIn("Alice Owner", "alice-profile@example.test", "Alice Store");
        String bobJwt = registerAndSignIn("Bob Owner", "bob-profile@example.test", "Bob Store");
        User alice = userRepository.findByEmail("alice-profile@example.test");
        User bob = userRepository.findByEmail("bob-profile@example.test");

        String response = mockMvc.perform(put("/api/user/profile")
                        .header("Authorization", "Bearer " + aliceJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName":"Alice Updated",
                                  "phone":"0611234567",
                                  "id":%d,
                                  "email":"attacker@example.test",
                                  "password":"replacement-password",
                                  "role":"ROLE_ADMIN",
                                  "status":"DISABLED",
                                  "storeId":%d,
                                  "branchId":98765
                                }
                                """.formatted(bob.getId(), bob.getStore().getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Alice Updated"))
                .andExpect(jsonPath("$.phone").value("0611234567"))
                .andExpect(jsonPath("$.email").value("alice-profile@example.test"))
                .andReturn()
                .getResponse()
                .getContentAsString();

        assertFalse(response.contains("password"));
        assertFalse(response.contains("role"));
        assertFalse(response.contains("storeId"));
        assertEquals(UserRole.ROLE_STORE_ADMIN, userRepository.findById(alice.getId()).orElseThrow().getRole());
        assertEquals(alice.getStore().getId(), userRepository.findById(alice.getId()).orElseThrow()
                .getStore().getId());
        assertEquals("Bob Owner", userRepository.findById(bob.getId()).orElseThrow().getFullName());

        mockMvc.perform(get("/api/user/profile").header("Authorization", "Bearer " + aliceJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Alice Updated"))
                .andExpect(jsonPath("$.email").value("alice-profile@example.test"))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.role").doesNotExist())
                .andExpect(jsonPath("$.storeId").doesNotExist());
    }

    @Test
    void storeAdminCanOnlyUpdateOwnStoreAndOtherRolesCannotManageStoreProfiles() throws Exception {
        String aliceJwt = registerAndSignIn("Store Owner Alice", "store-alice@example.test", "Store Alice");
        registerAndSignIn("Store Owner Bob", "store-bob@example.test", "Store Bob");
        User alice = userRepository.findByEmail("store-alice@example.test");
        User bob = userRepository.findByEmail("store-bob@example.test");

        String response = mockMvc.perform(put("/api/store/me")
                        .header("Authorization", "Bearer " + aliceJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "brand":"Updated Alice Store",
                                  "description":"Updated description",
                                  "storeType":"Retail",
                                  "contact":{
                                    "address":"Main Street 1",
                                    "phone":"0619876543",
                                    "email":"contact@example.test"
                                  },
                                  "id":%d,
                                  "status":"ACTIVE",
                                  "storeAdmin":{"id":%d}
                                }
                                """.formatted(bob.getStore().getId(), bob.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.brand").value("Updated Alice Store"))
                .andExpect(jsonPath("$.contact.email").value("contact@example.test"))
                .andReturn()
                .getResponse()
                .getContentAsString();

        assertFalse(response.contains("status"));
        assertFalse(response.contains("storeAdmin"));
        assertEquals("Updated Alice Store", storeRepository.findById(alice.getStore().getId())
                .orElseThrow().getBrand());
        assertEquals("Store Bob", storeRepository.findById(bob.getStore().getId()).orElseThrow().getBrand());
        assertEquals(pl.com.possystem.domain.StoreStatus.PENDING,
                storeRepository.findById(alice.getStore().getId()).orElseThrow().getStatus());

        String managerJwt = createUserAndSignIn(
                "store-manager@example.test", "Store Manager", UserRole.ROLE_STORE_MANAGER);
        for (UserRole role : List.of(
                UserRole.ROLE_BRANCH_MANAGER,
                UserRole.ROLE_BRANCH_CASHIER)) {
            String email = role.name().toLowerCase() + "@example.test";
            String jwt = createUserAndSignIn(email, role.name(), role);
            mockMvc.perform(get("/api/store/me").header("Authorization", "Bearer " + jwt))
                    .andExpect(status().isForbidden());
            mockMvc.perform(put("/api/store/me")
                            .header("Authorization", "Bearer " + jwt)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"brand":"Unauthorized Store Change"}
                                    """))
                    .andExpect(status().isForbidden());
        }

        mockMvc.perform(put("/api/user/profile")
                        .header("Authorization", "Bearer " + managerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fullName":"Manager Updated","phone":"0612222222"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Manager Updated"));
    }

    @Test
    void profileAndStoreUpdatesRejectInvalidRequestsAndMissingOwnStore() throws Exception {
        String storeAdminJwt = createUserAndSignIn(
                "unassigned-store-admin@example.test", "Unassigned Store Admin", UserRole.ROLE_STORE_ADMIN);

        mockMvc.perform(put("/api/user/profile")
                        .header("Authorization", "Bearer " + storeAdminJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fullName":" ","phone":"%s"}
                                """.formatted("x".repeat(256))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.fullName").exists())
                .andExpect(jsonPath("$.errors.phone").exists());

        mockMvc.perform(put("/api/store/me")
                        .header("Authorization", "Bearer " + storeAdminJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"brand":" ","contact":{"email":"not-an-email"}}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.brand").exists())
                .andExpect(jsonPath("$.errors['contact.email']").exists());

        mockMvc.perform(get("/api/store/me").header("Authorization", "Bearer " + storeAdminJwt))
                .andExpect(status().isNotFound());
    }

    private String registerAndSignIn(String fullName, String email, String brand) throws Exception {
        mockMvc.perform(post("/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "ownerFullName":"%s",
                                  "ownerEmail":"%s",
                                  "ownerPassword":"a-secure-test-password",
                                  "storeBrand":"%s"
                                }
                                """.formatted(fullName, email, brand)))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/auth/confirm-email")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"token":"%s"}
                                """.formatted(lastTokenSent())))
                .andExpect(status().isOk());

        return signIn(email, "a-secure-test-password");
    }

    private String createUserAndSignIn(String email, String fullName, UserRole role) throws Exception {
        User user = new User();
        user.setFullName(fullName);
        user.setEmail(email);
        user.setPassword(passwordEncoder.encode("a-secure-test-password"));
        user.setRole(role);
        user.setStatus(AccountStatus.ACTIVE);
        user.setEmailVerified(true);
        userRepository.saveAndFlush(user);
        return signIn(email, "a-secure-test-password");
    }

    private String signIn(String email, String password) throws Exception {
        String response = mockMvc.perform(post("/auth/signin")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","password":"%s"}
                                """.formatted(email, password)))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return JsonPath.read(response, "$.jwt");
    }

    private String lastTokenSent() {
        ArgumentCaptor<SimpleMailMessage> messageCaptor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender, atLeastOnce()).send(messageCaptor.capture());
        List<SimpleMailMessage> messages = messageCaptor.getAllValues();
        Matcher matcher = Pattern.compile("token=([A-Za-z0-9_-]+)")
                .matcher(messages.get(messages.size() - 1).getText());
        if (!matcher.find()) {
            throw new AssertionError("Email did not contain an account action token");
        }
        return matcher.group(1);
    }
}
