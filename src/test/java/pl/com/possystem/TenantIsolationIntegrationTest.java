package pl.com.possystem;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import pl.com.possystem.config.JWTProvider;
import pl.com.possystem.domain.AccountStatus;
import pl.com.possystem.domain.StoreStatus;
import pl.com.possystem.domain.UserRole;
import pl.com.possystem.entity.*;
import pl.com.possystem.repository.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class TenantIsolationIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private JWTProvider jwtProvider;
    @Autowired private StoreRepository storeRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private AuthSessionRepository authSessionRepository;
    @Autowired private BranchRepository branchRepository;
    @Autowired private CategoryRepository categoryRepository;
    @Autowired private ProductRepository productRepository;
    @Autowired private InventoryRepository inventoryRepository;
    @Autowired private CustomerRepository customerRepository;
    @Autowired private OrderRepository orderRepository;
    @Autowired private RefundRepository refundRepository;
    @Autowired private ShiftReportRepository shiftReportRepository;
    private Store storeA;
    private Store storeB;
    private Branch branchA;
    private Branch branchB;
    private Category categoryB;
    private Product productA;
    private Product productB;
    private Inventory inventoryA;
    private Inventory inventoryB;
    private Customer customerA;
    private Customer customerB;
    private User cashierB;
    private Order orderB;
    private Order orderA;
    private Refund refundB;
    private ShiftReport shiftReportB;
    private String tokenA;
    private String tokenB;
    private String tokenBranchManagerA;
    private String tokenStoreManagerA;
    private String tokenCashierA;
    private User branchManagerA;
    private User cashierA;

    @BeforeEach
    void setUp() {
        String suffix = UUID.randomUUID().toString();
        User adminA = saveUser("admin-a-" + suffix, UserRole.ROLE_STORE_ADMIN);
        User adminB = saveUser("admin-b-" + suffix, UserRole.ROLE_STORE_ADMIN);
        storeA = saveStore("tenant-a-" + suffix, adminA);
        storeB = saveStore("tenant-b-" + suffix, adminB);
        branchA = saveBranch("branch-a-" + suffix, storeA);
        branchB = saveBranch("branch-b-" + suffix, storeB);
        Category categoryA = categoryRepository.saveAndFlush(
                Category.builder().name("category-a-" + suffix).store(storeA).build());
        categoryB = categoryRepository.saveAndFlush(
                Category.builder().name("category-b-" + suffix).store(storeB).build());
        productA = productRepository.saveAndFlush(product("sku-a-" + suffix, storeA, categoryA));
        productB = productRepository.saveAndFlush(product("sku-b-" + suffix, storeB, categoryB));
        inventoryA = inventoryRepository.saveAndFlush(
                Inventory.builder().branch(branchA).product(productA).quantity(10).build());
        inventoryB = inventoryRepository.saveAndFlush(
                Inventory.builder().branch(branchB).product(productB).quantity(10).build());
        cashierB = saveUser("cashier-b-" + suffix, UserRole.ROLE_BRANCH_CASHIER);
        cashierB.setStore(storeB);
        cashierB.setBranch(branchB);
        cashierB = userRepository.saveAndFlush(cashierB);
        customerB = customerRepository.saveAndFlush(Customer.builder()
                .fullName("Customer B " + suffix)
                .email("customer-b-" + suffix + "@example.test")
                .store(storeB)
                .build());
        customerA = customerRepository.saveAndFlush(Customer.builder()
                .fullName("Customer A " + suffix)
                .email("customer-a-" + suffix + "@example.test")
                .store(storeA)
                .build());
        orderB = orderRepository.saveAndFlush(Order.builder()
                .branch(branchB)
                .cashier(cashierB)
                .customer(customerB)
                .totalAmount(new BigDecimal("10.00"))
                .items(List.of())
                .build());
        refundB = refundRepository.saveAndFlush(Refund.builder()
                .branch(branchB)
                .cashier(cashierB)
                .order(orderB)
                .amount(new BigDecimal("1.00"))
                .reason("test")
                .build());
        shiftReportB = shiftReportRepository.saveAndFlush(ShiftReport.builder()
                .branch(branchB)
                .cashier(cashierB)
                .shiftStart(LocalDateTime.now())
                .build());
        tokenA = tokenFor(adminA);
        tokenB = tokenFor(adminB);
        User storeManagerA = saveUser("manager-a-" + suffix, UserRole.ROLE_STORE_MANAGER);
        storeManagerA.setStore(storeA);
        storeManagerA = userRepository.saveAndFlush(storeManagerA);
        tokenStoreManagerA = tokenFor(storeManagerA);
        branchManagerA = saveUser("branch-manager-a-" + suffix, UserRole.ROLE_BRANCH_MANAGER);
        branchManagerA.setStore(storeA);
        branchManagerA.setBranch(branchA);
        branchManagerA = userRepository.saveAndFlush(branchManagerA);
        branchA.setManager(branchManagerA);
        branchRepository.saveAndFlush(branchA);
        tokenBranchManagerA = tokenFor(branchManagerA);
        cashierA = saveUser("cashier-a-" + suffix, UserRole.ROLE_BRANCH_CASHIER);
        cashierA.setStore(storeA);
        cashierA.setBranch(branchA);
        cashierA = userRepository.saveAndFlush(cashierA);
        tokenCashierA = tokenFor(cashierA);
        orderA = orderRepository.saveAndFlush(Order.builder()
                .branch(branchA)
                .cashier(cashierA)
                .customer(customerA)
                .totalAmount(new BigDecimal("9.00"))
                .items(List.of())
                .build());
    }

    @Test
    void storeAdminsCanReadOwnTenantButCannotReadOtherTenant() throws Exception {
        mockMvc.perform(get("/api/store/{id}", storeA.getId()).header("Authorization", bearer(tokenA)))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/store/{id}", storeB.getId()).header("Authorization", bearer(tokenA)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.trace").doesNotExist());
        mockMvc.perform(get("/api/store/{id}", storeA.getId()).header("Authorization", bearer(tokenB)))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/products/{storeId}", storeA.getId()).header("Authorization", bearer(tokenA)))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/products/{storeId}", storeB.getId()).header("Authorization", bearer(tokenA)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/branches/{id}", branchB.getId()).header("Authorization", bearer(tokenA)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/categories/store/{storeId}", storeB.getId())
                        .header("Authorization", bearer(tokenA)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/inventory/branch/{branchId}", branchB.getId())
                        .header("Authorization", bearer(tokenA)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/customers/{id}", customerB.getId())
                        .header("Authorization", bearer(tokenA)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/orders/get/{id}", orderB.getId())
                        .header("Authorization", bearer(tokenA)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/orders/branch/{branchId}", branchB.getId())
                        .header("Authorization", bearer(tokenA)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/refunds/{id}", refundB.getId())
                        .header("Authorization", bearer(tokenA)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/refunds/branch/{branchId}", branchB.getId())
                        .header("Authorization", bearer(tokenA)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/shift-reports/{id}", shiftReportB.getId())
                        .header("Authorization", bearer(tokenA)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/shift-reports/branch/{branchId}", branchB.getId())
                        .header("Authorization", bearer(tokenA)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/employees/store/{storeId}", storeB.getId())
                        .header("Authorization", bearer(tokenA)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/employees/branch/{branchId}", branchB.getId())
                        .header("Authorization", bearer(tokenA)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/user/{id}", cashierB.getId())
                        .header("Authorization", bearer(tokenA)))
                .andExpect(status().isForbidden());
    }

    @Test
    void customerListsAndSearchStayInsideTheCurrentTenant() throws Exception {
        mockMvc.perform(get("/api/customers").header("Authorization", bearer(tokenA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id").value(org.hamcrest.Matchers.contains(customerA.getId().intValue())));
        mockMvc.perform(get("/api/customers/search")
                        .param("keyword", currentSuffix())
                        .header("Authorization", bearer(tokenA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id").value(org.hamcrest.Matchers.contains(customerA.getId().intValue())));
        mockMvc.perform(get("/api/customers/{id}", customerB.getId())
                        .header("Authorization", bearer(tokenA)))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/customers").header("Authorization", bearer(tokenB)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id").value(org.hamcrest.Matchers.contains(customerB.getId().intValue())));
    }

    @Test
    void isolationWorksInBothDirectionsAndSystemAdminRemainsGlobal() throws Exception {
        mockMvc.perform(get("/api/store/{id}", storeB.getId()).header("Authorization", bearer(tokenB)))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/products/{storeId}", storeB.getId()).header("Authorization", bearer(tokenB)))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/store/{id}", storeA.getId()).header("Authorization", bearer(tokenB)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/products/{storeId}", storeA.getId()).header("Authorization", bearer(tokenB)))
                .andExpect(status().isForbidden());

        User systemAdmin = saveUser("platform-admin-" + UUID.randomUUID(), UserRole.ROLE_ADMIN);
        mockMvc.perform(get("/api/store/{id}", storeB.getId())
                        .header("Authorization", bearer(tokenFor(systemAdmin))))
                .andExpect(status().isOk());
    }

    @Test
    void storeManagerCanOperateAllBranchesAndCannotChangeStoreOwner() throws Exception {
        mockMvc.perform(post("/api/branches/create")
                        .header("Authorization", bearer(tokenStoreManagerA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"manager-created","address":"Address",
                                 "phoneNumber":"0610000000","email":"manager-created@example.test",
                                 "workingDays":["Monday"],"openTime":"09:00:00","closeTime":"17:00:00"}
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/branches/store/{storeId}", storeA.getId())
                        .header("Authorization", bearer(tokenStoreManagerA)))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/customers")
                        .header("Authorization", bearer(tokenStoreManagerA)))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/employees/store/{storeId}", storeA.getId())
                        .header("Authorization", bearer(tokenStoreManagerA)))
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/store/update/{id}", storeA.getId())
                        .header("Authorization", bearer(tokenStoreManagerA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"brand":"changed","description":"changed"}
                                """))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/store/delete/{id}", storeA.getId())
                        .header("Authorization", bearer(tokenStoreManagerA)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/store/{id}", storeB.getId())
                        .header("Authorization", bearer(tokenStoreManagerA)))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/employees/branch/{branchId}", branchA.getId())
                        .header("Authorization", bearer(tokenStoreManagerA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fullName":"Manager Cashier","email":"manager-cashier@example.test",
                                 "password":"secure-password","role":"ROLE_BRANCH_CASHIER",
                                 "branchId":%d}
                                """.formatted(branchA.getId())))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/employees/branch/{branchId}", branchB.getId())
                        .header("Authorization", bearer(tokenStoreManagerA)))
                .andExpect(status().isForbidden());
    }

    @Test
    void branchManagerIsLimitedToAssignedBranch() throws Exception {
        mockMvc.perform(get("/api/branches/{id}", branchA.getId())
                        .header("Authorization", bearer(tokenBranchManagerA)))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/branches/{id}", branchB.getId())
                        .header("Authorization", bearer(tokenBranchManagerA)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/branches/store/{storeId}", storeA.getId())
                        .header("Authorization", bearer(tokenBranchManagerA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", org.hamcrest.Matchers.hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(branchA.getId()));

        mockMvc.perform(get("/api/employees/branch/{branchId}", branchA.getId())
                        .header("Authorization", bearer(tokenBranchManagerA)))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/employees/branch/{branchId}", branchB.getId())
                        .header("Authorization", bearer(tokenBranchManagerA)))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/employees/branch/{branchId}", branchA.getId())
                        .header("Authorization", bearer(tokenBranchManagerA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fullName":"Branch Cashier","email":"branch-cashier-a@example.test",
                                 "password":"secure-password","role":"ROLE_BRANCH_CASHIER",
                                 "branchId":%d}
                                """.formatted(branchA.getId())))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/employees/branch/{branchId}", branchA.getId())
                        .header("Authorization", bearer(tokenBranchManagerA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fullName":"Branch Manager","email":"branch-manager-a2@example.test",
                                 "password":"secure-password","role":"ROLE_BRANCH_MANAGER",
                                 "branchId":%d}
                                """.formatted(branchA.getId())))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/branches/create")
                        .header("Authorization", bearer(tokenBranchManagerA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"forbidden","address":"Address","phoneNumber":"0610000000",
                                 "email":"forbidden@example.test","workingDays":["Monday"],
                                 "openTime":"09:00:00","closeTime":"17:00:00"}
                                """))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/inventory/branch/{branchId}", branchA.getId())
                        .header("Authorization", bearer(tokenBranchManagerA)))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/inventory/branch/{branchId}", branchB.getId())
                        .header("Authorization", bearer(tokenBranchManagerA)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/refunds/branch/{branchId}", branchA.getId())
                        .header("Authorization", bearer(tokenBranchManagerA)))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/refunds/branch/{branchId}", branchB.getId())
                        .header("Authorization", bearer(tokenBranchManagerA)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/shift-reports/branch/{branchId}", branchA.getId())
                        .header("Authorization", bearer(tokenBranchManagerA)))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/shift-reports/branch/{branchId}", branchB.getId())
                        .header("Authorization", bearer(tokenBranchManagerA)))
                .andExpect(status().isForbidden());
    }

    @Test
    void storeAdminCannotModifyOrDeleteAnotherTenantsResources() throws Exception {
        mockMvc.perform(put("/api/store/update/{id}", storeB.getId())
                        .header("Authorization", bearer(tokenA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"brand":"changed","description":"changed"}
                                """))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/store/delete/{id}", storeB.getId())
                        .header("Authorization", bearer(tokenA)))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/branches/update/{id}", branchB.getId())
                        .header("Authorization", bearer(tokenA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"changed","address":"changed","phoneNumber":"000",
                                 "email":"changed@example.com","workingDays":["Monday"],
                                 "openTime":"09:00:00","closeTime":"17:00:00"}
                                """))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/branches/delete/{id}", branchB.getId())
                        .header("Authorization", bearer(tokenA)))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/products/update/{id}", productB.getId())
                        .header("Authorization", bearer(tokenA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"changed","sku":"%s","mrp":10,"sellingPrice":9}
                                """.formatted(productB.getSku())))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/products/delete/{id}", productB.getId())
                        .header("Authorization", bearer(tokenA)))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/categories/update/{id}", categoryB.getId())
                        .header("Authorization", bearer(tokenA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"changed"}
                                """))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/categories/delete/{id}", categoryB.getId())
                        .header("Authorization", bearer(tokenA)))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/inventory/update")
                        .param("id", inventoryB.getId().toString())
                        .header("Authorization", bearer(tokenA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"quantity":99}
                                """))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/inventory/delete")
                        .param("id", inventoryB.getId().toString())
                        .header("Authorization", bearer(tokenA)))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/customers/update/{id}", customerB.getId())
                        .header("Authorization", bearer(tokenA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fullName":"changed","email":"changed@example.test"}
                                """))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/customers/delete/{id}", customerB.getId())
                        .header("Authorization", bearer(tokenA)))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/refunds/{id}", refundB.getId())
                        .header("Authorization", bearer(tokenA)))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/employees/delete/{id}", cashierB.getId())
                        .header("Authorization", bearer(tokenA)))
                .andExpect(status().isForbidden());

        org.junit.jupiter.api.Assertions.assertEquals("tenant-b-" + currentSuffix(), storeB.getBrand());
        org.junit.jupiter.api.Assertions.assertEquals("branch-b-" + currentSuffix(), branchB.getName());
        org.junit.jupiter.api.Assertions.assertEquals("sku-b-" + currentSuffix(), productB.getSku());
        org.junit.jupiter.api.Assertions.assertEquals("category-b-" + currentSuffix(), categoryB.getName());
        org.junit.jupiter.api.Assertions.assertEquals(10, inventoryB.getQuantity());
        org.junit.jupiter.api.Assertions.assertEquals("Customer B " + currentSuffix(), customerB.getFullName());
        org.junit.jupiter.api.Assertions.assertNotNull(orderRepository.findById(orderB.getId()).orElse(null));
        org.junit.jupiter.api.Assertions.assertNotNull(refundRepository.findById(refundB.getId()).orElse(null));
        org.junit.jupiter.api.Assertions.assertNotNull(
                shiftReportRepository.findById(shiftReportB.getId()).orElse(null));
        org.junit.jupiter.api.Assertions.assertNotNull(userRepository.findById(cashierB.getId()).orElse(null));
    }

    @Test
    void branchCashierCannotManageInventoryOrAccessAnotherBranch() throws Exception {
        User cashier = saveUser("cashier-" + UUID.randomUUID(), UserRole.ROLE_BRANCH_CASHIER);
        cashier.setStore(storeA);
        cashier.setBranch(branchA);
        userRepository.saveAndFlush(cashier);
        String cashierToken = tokenFor(cashier);

        Branch otherBranchInSameStore = saveBranch("branch-a2-" + UUID.randomUUID(), storeA);
        mockMvc.perform(get("/api/branches/{id}", branchA.getId())
                        .header("Authorization", bearer(cashierToken)))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/branches/{id}", otherBranchInSameStore.getId())
                        .header("Authorization", bearer(cashierToken)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/branches/{id}", branchB.getId())
                        .header("Authorization", bearer(cashierToken)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/employees/branch/{branchId}", branchA.getId())
                        .header("Authorization", bearer(cashierToken)))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/employees/update/{id}", cashier.getId())
                        .header("Authorization", bearer(cashierToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fullName":"Escalated","email":"escalated@example.test",
                                 "role":"ROLE_BRANCH_MANAGER","branchId":%d}
                                """.formatted(branchA.getId())))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/inventory/update")
                        .param("id", inventoryB.getId().toString())
                        .header("Authorization", bearer(cashierToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"quantity":99}
                                """))
                .andExpect(status().isForbidden());
        org.junit.jupiter.api.Assertions.assertEquals(10, inventoryB.getQuantity());
    }

    @Test
    void branchCashierCanSellAndUseOwnShiftButCannotManageAdminData() throws Exception {
        mockMvc.perform(post("/api/shift-reports/start")
                        .header("Authorization", bearer(tokenCashierA)))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/shift-reports/current")
                        .header("Authorization", bearer(tokenCashierA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cashierId").value(cashierA.getId()));
        mockMvc.perform(get("/api/shift-reports/cashier/{id}", cashierA.getId())
                        .header("Authorization", bearer(tokenCashierA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].cashierId").value(cashierA.getId()));
        mockMvc.perform(patch("/api/shift-reports/end")
                        .header("Authorization", bearer(tokenCashierA)))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/orders/get/{id}", orderB.getId())
                        .header("Authorization", bearer(tokenCashierA)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/orders/cashier/{id}", cashierB.getId())
                        .header("Authorization", bearer(tokenCashierA)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/refunds/{id}", refundB.getId())
                        .header("Authorization", bearer(tokenCashierA)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/shift-reports/{id}", shiftReportB.getId())
                        .header("Authorization", bearer(tokenCashierA)))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/refunds/create")
                        .header("Authorization", bearer(tokenCashierA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"orderId":%d,"amount":1,"reason":"test"}
                                """.formatted(orderB.getId())))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/inventory/update")
                        .param("id", inventoryB.getId().toString())
                        .header("Authorization", bearer(tokenCashierA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"quantity":999}
                                """))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/products/update/{id}", productB.getId())
                        .header("Authorization", bearer(tokenCashierA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"changed","sku":"%s","mrp":99,"sellingPrice":98}
                                """.formatted(productB.getSku())))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/employees/update/{id}", cashierB.getId())
                        .header("Authorization", bearer(tokenCashierA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fullName":"changed","email":"changed@example.test",
                                 "role":"ROLE_BRANCH_CASHIER","branchId":%d}
                                """.formatted(branchB.getId())))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/employees/delete/{id}", cashierB.getId())
                        .header("Authorization", bearer(tokenCashierA)))
                .andExpect(status().isForbidden());
    }

    @Test
    void branchManagerCanOnlyUseOwnShiftAndSeeCashierShiftsInOwnBranch() throws Exception {
        mockMvc.perform(post("/api/shift-reports/start")
                        .header("Authorization", bearer(tokenCashierA)))
                .andExpect(status().isOk());

        mockMvc.perform(patch("/api/shift-reports/end")
                        .header("Authorization", bearer(tokenBranchManagerA)))
                .andExpect(status().isConflict());
        org.junit.jupiter.api.Assertions.assertNull(
                shiftReportRepository.findTopByCashierAndShiftEndIsNullOrderByShiftStartDesc(cashierA)
                        .orElseThrow().getShiftEnd());

        mockMvc.perform(get("/api/shift-reports/branch/current/active")
                        .header("Authorization", bearer(tokenBranchManagerA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].cashierId")
                        .value(org.hamcrest.Matchers.contains(cashierA.getId().intValue())));

        mockMvc.perform(post("/api/shift-reports/start")
                        .header("Authorization", bearer(tokenBranchManagerA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cashierId").value(branchManagerA.getId()))
                .andExpect(jsonPath("$.branchId").value(branchA.getId()));
        mockMvc.perform(post("/api/shift-reports/start")
                        .header("Authorization", bearer(tokenBranchManagerA)))
                .andExpect(status().isConflict());

        mockMvc.perform(get("/api/shift-reports/current")
                        .header("Authorization", bearer(tokenBranchManagerA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cashierId").value(branchManagerA.getId()));
        mockMvc.perform(get("/api/shift-reports/cashier/{id}", branchManagerA.getId())
                        .header("Authorization", bearer(tokenBranchManagerA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].cashierId").value(branchManagerA.getId()));
        mockMvc.perform(get("/api/shift-reports/cashier/{id}", cashierA.getId())
                        .header("Authorization", bearer(tokenBranchManagerA)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/shift-reports/cashier/{id}", cashierB.getId())
                        .header("Authorization", bearer(tokenBranchManagerA)))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/shift-reports/end")
                        .header("Authorization", bearer(tokenBranchManagerA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cashierId").value(branchManagerA.getId()));
        org.junit.jupiter.api.Assertions.assertNull(
                shiftReportRepository.findTopByCashierAndShiftEndIsNullOrderByShiftStartDesc(cashierA)
                        .orElseThrow().getShiftEnd());
    }

    @Test
    void branchManagerMustHaveAnAssignedBranchToStartAShift() throws Exception {
        User unassignedManager = saveUser(
                "unassigned-manager-" + UUID.randomUUID(), UserRole.ROLE_BRANCH_MANAGER);
        unassignedManager.setStore(storeA);
        unassignedManager = userRepository.saveAndFlush(unassignedManager);

        mockMvc.perform(post("/api/shift-reports/start")
                        .header("Authorization", bearer(tokenFor(unassignedManager))))
                .andExpect(status().isForbidden());
    }

    @Test
    void anOrderCanOnlyBeRefundedOnce() throws Exception {
        mockMvc.perform(post("/api/refunds/create")
                        .header("Authorization", bearer(tokenB))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"orderId":%d,"amount":1,"reason":"duplicate attempt"}
                                """.formatted(orderB.getId())))
                .andExpect(status().isConflict());
    }

    @Test
    void cashierTransactionsRequireAnActiveShiftAndRefundsRespectOrderTotal() throws Exception {
        mockMvc.perform(post("/api/orders/create")
                        .header("Authorization", bearer(tokenCashierA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"items":[{"productId":%d,"quantity":1}],"paymentType":"CASH"}
                                """.formatted(productA.getId())))
                .andExpect(status().isConflict());
        org.junit.jupiter.api.Assertions.assertEquals(10, inventoryA.getQuantity());

        mockMvc.perform(post("/api/refunds/create")
                        .header("Authorization", bearer(tokenCashierA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"orderId":%d,"amount":1,"reason":"no active shift"}
                                """.formatted(orderA.getId())))
                .andExpect(status().isConflict());

        mockMvc.perform(post("/api/shift-reports/start")
                        .header("Authorization", bearer(tokenCashierA)))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/orders/create")
                        .header("Authorization", bearer(tokenCashierA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"items":[{"productId":%d,"quantity":1}],"paymentType":"CASH"}
                                """.formatted(productA.getId())))
                .andExpect(status().isOk());
        org.junit.jupiter.api.Assertions.assertEquals(9, inventoryA.getQuantity());

        mockMvc.perform(post("/api/refunds/create")
                        .header("Authorization", bearer(tokenCashierA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"orderId":%d,"amount":10,"reason":"too much"}
                                """.formatted(orderA.getId())))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/refunds/create")
                        .header("Authorization", bearer(tokenCashierA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"orderId":%d,"amount":9,"reason":"valid"}
                                """.formatted(orderA.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.shiftReportId").isNumber());

        mockMvc.perform(post("/api/refunds/create")
                        .header("Authorization", bearer(tokenCashierA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"orderId":%d,"amount":9,"reason":"duplicate"}
                                """.formatted(orderA.getId())))
                .andExpect(status().isConflict());

        mockMvc.perform(patch("/api/shift-reports/end")
                        .header("Authorization", bearer(tokenCashierA)))
                .andExpect(status().isOk());
        mockMvc.perform(patch("/api/shift-reports/end")
                        .header("Authorization", bearer(tokenCashierA)))
                .andExpect(status().isConflict());
    }

    private User saveUser(String email, UserRole role) {
        User user = new User();
        user.setFullName(email);
        user.setEmail(email + "@example.test");
        user.setPassword("not-used");
        user.setRole(role);
        user.setStatus(AccountStatus.ACTIVE);
        return userRepository.saveAndFlush(user);
    }

    private Store saveStore(String brand, User admin) {
        Store store = new Store();
        store.setBrand(brand);
        store.setStoreAdmin(admin);
        store = storeRepository.saveAndFlush(store);
        store.setStatus(StoreStatus.ACTIVE);
        store = storeRepository.saveAndFlush(store);
        admin.setStore(store);
        userRepository.saveAndFlush(admin);
        return store;
    }

    private Branch saveBranch(String name, Store store) {
        return branchRepository.saveAndFlush(Branch.builder()
                .name(name)
                .store(store)
                .workingDays(List.of("Monday"))
                .build());
    }

    private Product product(String sku, Store store, Category category) {
        return Product.builder()
                .sku(sku)
                .name(sku)
                .mrp(new BigDecimal("10.00"))
                .sellingPrice(new BigDecimal("9.00"))
                .store(store)
                .category(category)
                .build();
    }

    private String tokenFor(User user) {
        String sessionId = UUID.randomUUID().toString();
        AuthSession session = new AuthSession();
        session.setUser(user);
        session.setSessionId(sessionId);
        session.setRefreshTokenHash(UUID.randomUUID().toString().replace("-", ""));
        session.setCredentialVersion(user.getCredentialVersion());
        session.setCreatedAt(LocalDateTime.now());
        session.setExpiresAt(LocalDateTime.now().plusDays(14));
        authSessionRepository.saveAndFlush(session);
        return jwtProvider.generateToken(new UsernamePasswordAuthenticationToken(
                user.getEmail(), null,
                List.of(new SimpleGrantedAuthority(user.getRole().name()))),
                user.getCredentialVersion(), sessionId);
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }

    private String currentSuffix() {
        return storeA.getBrand().substring("tenant-a-".length());
    }
}
