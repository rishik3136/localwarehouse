package com.localwarehouse.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.localwarehouse.dto.StockItemRequest;
import com.localwarehouse.dto.MarketplaceOrderRequest;
import com.localwarehouse.dto.PaymentRequest;
import com.localwarehouse.dto.OutOfStockRequestPayload;
import com.localwarehouse.dto.ProductReservationRequest;
import com.localwarehouse.dto.ProductBatchInput;
import com.localwarehouse.dto.StockBatchDetails;
import com.localwarehouse.model.AccountRole;
import com.localwarehouse.model.LedgerDirection;
import com.localwarehouse.model.OrderStatus;
import com.localwarehouse.model.OutOfStockStatus;
import com.localwarehouse.model.ReservationStatus;
import com.localwarehouse.model.PaymentMethod;
import com.localwarehouse.model.StockHistoryEntry;
import com.localwarehouse.repository.LedgerEntryRepository;
import com.localwarehouse.repository.MarketplaceOrderRepository;
import com.localwarehouse.repository.AppUserRepository;
import com.localwarehouse.repository.StockRepository;
import com.localwarehouse.repository.StockHistoryRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.JsonNode;
import jakarta.persistence.EntityManager;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import org.mockito.ArgumentCaptor;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.util.UriComponentsBuilder;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

@SpringBootTest(properties = {
    "spring.datasource.url=jdbc:h2:mem:localwarehouse-test;DB_CLOSE_DELAY=-1",
    "spring.datasource.username=sa",
    "spring.datasource.password=",
    "spring.datasource.driver-class-name=org.h2.Driver",
    "spring.jpa.hibernate.ddl-auto=create-drop",
    "spring.mail.host=smtp.test.local",
    "app.admin.email=admin@test.local",
    "app.admin.password=AdminTestPassword123"
})
@AutoConfigureMockMvc
class StockServiceSecurityTest {
    @MockitoBean
    private JavaMailSender mailSender;

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private StockService stockService;

    @Autowired
    private AccountService accountService;

    @Autowired
    private AppUserRepository users;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private MarketplaceService marketplaceService;

    @Autowired
    private CustomerCommerceService customerCommerceService;

    @Autowired
    private AiInventoryService aiInventoryService;

    @Autowired
    private ProductBatchService productBatchService;

    @Autowired
    private StockHistoryService stockHistoryService;

    @Autowired
    private MarketplaceOrderService marketplaceOrderService;

    @Autowired
    private LedgerEntryRepository ledgerEntries;

    @Autowired
    private MarketplaceOrderRepository marketplaceOrders;

    @Autowired
    private StockRepository stockRepository;

    @Autowired
    private AdminDashboardService adminDashboardService;

    @Autowired
    private StockHistoryRepository stockHistoryRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private EntityManager entityManager;

    @Test
    @Transactional
    void storeOwnerCanRegisterSignInAndOpenPrivateDashboard() throws Exception {
        mockMvc.perform(get("/register"))
            .andExpect(status().isOk())
            .andExpect(view().name("register"));
        mockMvc.perform(get("/customer/register"))
            .andExpect(status().isOk())
            .andExpect(view().name("customer-register"));

        mockMvc.perform(post("/register").with(csrf())
                .param("email", "newowner@example.test")
                .param("password", "NewOwnerPassword123")
                .param("storeName", "New Owner Store")
                .param("city", "Bengaluru"))
            .andExpect(status().is3xxRedirection())
            .andExpect(redirectedUrl("/login?registered"));

        var login = mockMvc.perform(post("/login").with(csrf())
                .param("username", "newowner@example.test")
                .param("password", "NewOwnerPassword123"))
            .andExpect(status().is3xxRedirection())
            .andExpect(redirectedUrl("/dashboard"))
            .andReturn();

        MockHttpSession session = (MockHttpSession) login.getRequest().getSession(false);
        mockMvc.perform(get("/dashboard").session(session))
            .andExpect(status().isOk())
            .andExpect(view().name("dashboard"));
        mockMvc.perform(get("/marketplace").session(session))
            .andExpect(status().isOk())
            .andExpect(view().name("marketplace"));
        mockMvc.perform(get("/my-extra-stock").session(session))
            .andExpect(status().isOk())
            .andExpect(view().name("my-extra-stock"));
        mockMvc.perform(get("/store/customer-activity").session(session))
            .andExpect(status().isOk())
            .andExpect(view().name("store-customer-activity"));
        mockMvc.perform(get("/scanner").session(session))
            .andExpect(status().isOk())
            .andExpect(view().name("scanner"));
        mockMvc.perform(get("/batches").session(session))
            .andExpect(status().isOk())
            .andExpect(view().name("batches"));
        mockMvc.perform(get("/stock-history").session(session))
            .andExpect(status().isOk())
            .andExpect(view().name("stock-history"));
        mockMvc.perform(get("/insights").session(session))
            .andExpect(status().isOk())
            .andExpect(view().name("insights"));
        mockMvc.perform(get("/api/ai/forecast").session(session))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.predictions").isArray());
        mockMvc.perform(get("/orders").session(session))
            .andExpect(status().isOk())
            .andExpect(view().name("orders"));
        mockMvc.perform(get("/invoices").session(session))
            .andExpect(status().isOk())
            .andExpect(view().name("invoices"));
        mockMvc.perform(get("/ledger").session(session))
            .andExpect(status().isOk())
            .andExpect(view().name("ledger"));

        var createResult = mockMvc.perform(post("/api/stock").session(session).with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"productName\":\"Rice\",\"category\":\"Groceries\",\"quantity\":10,\"price\":42.50,\"marketplaceQuantity\":3,\"lowStockThreshold\":4,\"barcode\":\"1234567890123\"}"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.productName").value("Rice"))
            .andExpect(jsonPath("$.barcode").value("1234567890123"))
            .andExpect(jsonPath("$.lowStockThreshold").value(4))
            .andReturn();
        JsonNode created = objectMapper.readTree(createResult.getResponse().getContentAsString());
        long stockId = created.get("id").asLong();

        mockMvc.perform(get("/products/" + stockId).session(session))
            .andExpect(status().isOk())
            .andExpect(view().name("product"));
        mockMvc.perform(get("/api/stock/" + stockId + "/qr").session(session))
            .andExpect(status().isOk())
            .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
                .contentTypeCompatibleWith(MediaType.IMAGE_PNG));
        mockMvc.perform(get("/api/stock/lookup").session(session).param("code", "1234567890123"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(stockId))
            .andExpect(jsonPath("$.productName").value("Rice"));

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/api/stock/" + stockId)
                .session(session).with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"productName\":\"Rice\",\"category\":\"Groceries\",\"quantity\":12,\"price\":43.00,\"marketplaceQuantity\":2,\"lowStockThreshold\":2,\"barcode\":\"1234567890123\",\"reason\":\"Stock count correction\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.quantity").value(12))
            .andExpect(jsonPath("$.marketplaceQuantity").value(2))
            .andExpect(jsonPath("$.lowStockThreshold").value(2));
        var history = stockHistoryService.search("Stock count correction", stockId, "newowner@example.test");
        assertEquals(1, history.size());
        assertEquals(10, history.get(0).previousQuantity());
        assertEquals(12, history.get(0).updatedQuantity());
    }

    @Test
    void marketplaceOrderBillingAndLedgerPagesRequireAuthentication() throws Exception {
        for (String path : new String[] {"/dashboard", "/marketplace", "/my-extra-stock", "/scanner",
            "/products/1", "/batches", "/stock-history", "/orders", "/invoices", "/ledger", "/customer/home",
            "/store/customer-activity"}) {
            mockMvc.perform(get(path))
                .andExpect(status().is3xxRedirection());
        }
    }

    @Test
    @Transactional
    void adminLoginIsSeparateAndStoreOwnersCannotEnterAdminDashboard() throws Exception {
        var owner = accountService.registerStoreOwner(
            "admin-isolation-owner@example.test", "AdminIsolationOwnerPassword123", "Private Store", "Bengaluru");
        mockMvc.perform(get("/admin/login"))
            .andExpect(status().isOk())
            .andExpect(view().name("admin-login"));
        mockMvc.perform(get("/admin/dashboard"))
            .andExpect(status().is3xxRedirection());

        mockMvc.perform(post("/admin/login").with(csrf())
                .param("username", "admin@test.local")
                .param("password", "incorrect-admin-password"))
            .andExpect(status().is3xxRedirection())
            .andExpect(redirectedUrl("/admin/login?error"));

        var adminLogin = mockMvc.perform(post("/admin/login").with(csrf())
                .param("username", "admin@test.local")
                .param("password", "AdminTestPassword123"))
            .andExpect(status().is3xxRedirection())
            .andExpect(redirectedUrl("/admin/dashboard"))
            .andReturn();
        MockHttpSession adminSession = (MockHttpSession) adminLogin.getRequest().getSession(false);
        mockMvc.perform(get("/admin/dashboard").session(adminSession))
            .andExpect(status().isOk())
            .andExpect(view().name("admin-dashboard"));
        mockMvc.perform(get("/admin/api/overview").session(adminSession))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.storeOwners").value(1))
            .andExpect(jsonPath("$.productsList").isArray());

        var ownerLogin = mockMvc.perform(post("/login").with(csrf())
                .param("username", owner.getEmail())
                .param("password", "AdminIsolationOwnerPassword123"))
            .andExpect(status().is3xxRedirection())
            .andExpect(redirectedUrl("/dashboard"))
            .andReturn();
        MockHttpSession ownerSession = (MockHttpSession) ownerLogin.getRequest().getSession(false);
        mockMvc.perform(get("/admin/dashboard").session(ownerSession))
            .andExpect(status().isForbidden());
        mockMvc.perform(get("/admin/api/overview").session(ownerSession))
            .andExpect(status().isForbidden());

        mockMvc.perform(post("/admin/logout").session(adminSession).with(csrf()))
            .andExpect(status().is3xxRedirection())
            .andExpect(redirectedUrl("/admin/login?logout"));
    }

    @Test
    @Transactional
    void adminCanDisableOnlyStoreOwnerAccounts() throws Exception {
        var owner = accountService.registerStoreOwner(
            "disable-owner@example.test", "DisableOwnerPassword123", "Disable Store", "Bengaluru");
        var ownerLogin = mockMvc.perform(post("/login").with(csrf())
                .param("username", owner.getEmail())
                .param("password", "DisableOwnerPassword123"))
            .andExpect(status().is3xxRedirection())
            .andReturn();
        MockHttpSession ownerSession = (MockHttpSession) ownerLogin.getRequest().getSession(false);
        var disabled = adminDashboardService.setStoreOwnerEnabled(owner.getId(), false, "admin@test.local");
        assertEquals(false, disabled.enabled());
        assertEquals(false, accountService.loadUserByUsername(owner.getEmail()).isEnabled());
        mockMvc.perform(get("/dashboard").session(ownerSession))
            .andExpect(status().is3xxRedirection())
            .andExpect(redirectedUrl("/login?disabled"));
        assertThrows(IllegalArgumentException.class,
            () -> adminDashboardService.setStoreOwnerEnabled(
                users.findByEmailIgnoreCase("admin@test.local").orElseThrow().getId(),
                false, "admin@test.local"));
    }

    @Test
    @Transactional
    void customerRegistrationAndLoginUseCustomerWorkspace() throws Exception {
        mockMvc.perform(post("/customer/register").with(csrf())
                .param("email", "newcustomer@example.test")
                .param("password", "NewCustomerPassword123")
                .param("city", "Bengaluru"))
            .andExpect(status().is3xxRedirection())
            .andExpect(redirectedUrl("/login?registered"));

        var login = mockMvc.perform(post("/login").with(csrf())
                .param("username", "newcustomer@example.test")
                .param("password", "NewCustomerPassword123"))
            .andExpect(status().is3xxRedirection())
            .andExpect(redirectedUrl("/customer/home"))
            .andReturn();
        MockHttpSession session = (MockHttpSession) login.getRequest().getSession(false);
        mockMvc.perform(get("/customer/home").session(session))
            .andExpect(status().isOk())
            .andExpect(view().name("customer-home"));
        mockMvc.perform(get("/dashboard").session(session))
            .andExpect(status().is3xxRedirection())
            .andExpect(redirectedUrl("/customer/home"));
        mockMvc.perform(get("/api/customer/products").session(session))
            .andExpect(status().isOk());
        mockMvc.perform(get("/api/customer/recommendations").session(session))
            .andExpect(status().isOk());
        mockMvc.perform(get("/insights").session(session))
            .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/ai/forecast").session(session))
            .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/store/customer-reservations").session(session))
            .andExpect(status().isForbidden());
    }

    @Test
    @Transactional
    void passwordResetEmailChangesPasswordAndInvalidatesTheLink() throws Exception {
        mockMvc.perform(get("/forgot-password"))
            .andExpect(status().isOk())
            .andExpect(view().name("forgot-password"));

        mockMvc.perform(post("/forgot-password").with(csrf())
                .param("email", "unknown@example.test"))
            .andExpect(status().is3xxRedirection())
            .andExpect(redirectedUrl("/forgot-password"));
        verify(mailSender, never()).send(any(SimpleMailMessage.class));

        accountService.registerStoreOwner(
            "reset@example.test", "OriginalResetPassword123", "Reset Store", "Bengaluru");
        mockMvc.perform(post("/forgot-password").with(csrf())
                .param("email", "RESET@Example.Test"))
            .andExpect(status().is3xxRedirection())
            .andExpect(redirectedUrl("/forgot-password"));

        ArgumentCaptor<SimpleMailMessage> emailCaptor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(emailCaptor.capture());
        String resetUrl = java.util.Arrays.stream(emailCaptor.getValue().getText().split("\\R"))
            .filter(line -> line.startsWith("http://"))
            .findFirst()
            .orElseThrow();
        String token = UriComponentsBuilder.fromUriString(resetUrl)
            .build()
            .getQueryParams()
            .getFirst("token");
        assertNotNull(token);

        mockMvc.perform(post("/reset-password").with(csrf())
                .param("token", token)
                .param("password", "UpdatedResetPassword123")
                .param("confirmPassword", "UpdatedResetPassword123"))
            .andExpect(status().is3xxRedirection())
            .andExpect(redirectedUrl("/login?passwordReset"));

        mockMvc.perform(post("/reset-password").with(csrf())
                .param("token", token)
                .param("password", "AnotherResetPassword123")
                .param("confirmPassword", "AnotherResetPassword123"))
            .andExpect(status().isOk())
            .andExpect(view().name("reset-password"));

        mockMvc.perform(post("/login").with(csrf())
                .param("username", "reset@example.test")
                .param("password", "OriginalResetPassword123"))
            .andExpect(status().is3xxRedirection())
            .andExpect(redirectedUrl("/login?error"));

        mockMvc.perform(post("/login").with(csrf())
                .param("username", " RESET@Example.Test ")
                .param("password", "UpdatedResetPassword123"))
            .andExpect(status().is3xxRedirection())
            .andExpect(redirectedUrl("/dashboard"));
    }

    @Test
    @Transactional
    void storeOwnersCanOnlyAccessTheirOwnInventoryAndAdminCanSeeAllStores() {
        var firstOwner = accountService.registerStoreOwner(
            "first@example.test", "FirstStorePassword123", "First Store", "Bengaluru");
        var secondOwner = accountService.registerStoreOwner(
            "second@example.test", "SecondStorePassword123", "Second Store", "Mysuru");

        assertEquals(AccountRole.STORE_OWNER, firstOwner.getRole());
        assertNotEquals("FirstStorePassword123", firstOwner.getPasswordHash());
        assertTrue(passwordEncoder.matches("FirstStorePassword123", firstOwner.getPasswordHash()));

        var created = stockService.create(
            new StockItemRequest("Coffee", "Grocery", 8, new java.math.BigDecimal("4.25"), 0, 3, secondOwner.getId(), null, null),
            firstOwner.getEmail());

        assertEquals(0, stockRepository.findById(created.id()).orElseThrow().getReservedQuantity());
        assertEquals(firstOwner.getId(), created.ownerId());
        assertEquals("First Store", created.storeName());
        assertEquals(1, stockService.all(null, null, firstOwner.getEmail()).size());
        assertEquals(0, stockService.all(null, null, secondOwner.getEmail()).size());
        assertThrows(AccessDeniedException.class,
            () -> stockService.delete(created.id(), secondOwner.getEmail()));
        assertThrows(AccessDeniedException.class,
            () -> stockHistoryService.search(null, created.id(), secondOwner.getEmail()));
        assertEquals(1, stockService.all(null, null, "admin@test.local").size());
        assertEquals(AccountRole.ADMIN,
            users.findByEmailIgnoreCase("admin@test.local").orElseThrow().getRole());
    }

    @Test
    @Transactional
    void quantityChangesAreAutomaticallyRecordedAsPurchasesOrSales() {
        var owner = accountService.registerStoreOwner(
            "movement-owner@example.test", "MovementOwnerPassword123", "Movement Store", "Bengaluru");
        var created = stockService.create(
            new StockItemRequest("Rice", "Grocery", 5, new java.math.BigDecimal("4.25"), 0, 3, null, null, null),
            owner.getEmail());

        stockService.update(created.id(),
            new StockItemRequest("Rice", "Grocery", 8, new java.math.BigDecimal("4.25"), 0, 3, null, null, null),
            owner.getEmail());
        stockService.changeQuantity(created.id(), -1, null, owner.getEmail());

        var history = stockHistoryRepository.findAllByStockItem_IdOrderByCreatedAtDesc(created.id());
        assertTrue(history.stream().anyMatch(entry ->
            entry.getPreviousQuantity() == 5 && entry.getUpdatedQuantity() == 8
                && "Purchase".equals(entry.getReason())));
        assertTrue(history.stream().anyMatch(entry ->
            entry.getPreviousQuantity() == 8 && entry.getUpdatedQuantity() == 7
                && "Sale".equals(entry.getReason())));
    }

    @Test
    @Transactional
    void productBarcodesAndQrCodesAreUniqueAndRemainStoreScoped() {
        var owner = accountService.registerStoreOwner(
            "code-owner@example.test", "CodeOwnerPassword123", "Code Store", "Bengaluru");
        var otherOwner = accountService.registerStoreOwner(
            "other-code-owner@example.test", "OtherCodePassword123", "Other Code Store", "Bengaluru");
        var product = stockService.create(
            new StockItemRequest("Tea", "Grocery", 6, new java.math.BigDecimal("5.00"), 0, 2, null, "TEA-123", null),
            owner.getEmail());

        assertThrows(IllegalArgumentException.class, () -> stockService.create(
            new StockItemRequest("Another tea", "Grocery", 2, new java.math.BigDecimal("6.00"), 0, 1, null, "tea-123", null),
            owner.getEmail()));
        assertThrows(AccessDeniedException.class,
            () -> stockService.lookupByCode("TEA-123", otherOwner.getEmail()));

        byte[] qrImage = stockService.qrCode(product.id(), owner.getEmail());
        assertTrue(qrImage.length > 100);
        var savedProduct = stockRepository.findById(product.id()).orElseThrow();
        var qrMatch = stockService.lookupByCode("LW:PRODUCT:" + savedProduct.getQrToken(), owner.getEmail());
        assertEquals(product.id(), qrMatch.id());
    }

    @Test
    @Transactional
    void customerReservationAllocatesStockUntilOwnerFulfillsIt() {
        var owner = accountService.registerStoreOwner(
            "reservation-owner@example.test", "ReservationOwnerPassword123", "Reservation Store", "Bengaluru");
        var customer = accountService.registerCustomer(
            "reservation-customer@example.test", "ReservationCustomerPassword123", "Bengaluru");
        var product = stockService.create(
            new StockItemRequest("Fresh bread", "Bakery", 5, new java.math.BigDecimal("3.50"), 0, 1, null, null, null),
            owner.getEmail());

        assertEquals(AccountRole.CUSTOMER, customer.getRole());
        var reservation = customerCommerceService.reserve(
            new ProductReservationRequest(product.id(), 3), customer.getEmail());
        assertEquals(ReservationStatus.PENDING, reservation.status());
        assertEquals(3, stockRepository.findById(product.id()).orElseThrow().getReservedQuantity());
        assertEquals(2, customerCommerceService.products(null, customer.getEmail()).get(0).availableQuantity());
        assertThrows(IllegalArgumentException.class, () -> customerCommerceService.reserve(
            new ProductReservationRequest(product.id(), 3), customer.getEmail()));
        assertThrows(AccessDeniedException.class, () -> stockService.create(
            new StockItemRequest("Unauthorized", "Other", 1, new java.math.BigDecimal("1.00"), 0, 1, null, null, null),
            customer.getEmail()));

        assertEquals(ReservationStatus.APPROVED,
            customerCommerceService.manageReservation(reservation.id(), "approve", owner.getEmail()).status());
        assertEquals(ReservationStatus.FULFILLED,
            customerCommerceService.manageReservation(reservation.id(), "fulfill", owner.getEmail()).status());
        var afterFulfillment = stockRepository.findById(product.id()).orElseThrow();
        assertEquals(2, afterFulfillment.getQuantity());
        assertEquals(0, afterFulfillment.getReservedQuantity());
        assertEquals("Bakery", customerCommerceService.recommendations(customer.getEmail()).get(0).category());
        var secondReservation = customerCommerceService.reserve(
            new ProductReservationRequest(product.id(), 1), customer.getEmail());
        customerCommerceService.manageReservation(secondReservation.id(), "approve", owner.getEmail());
        assertEquals(ReservationStatus.REJECTED,
            customerCommerceService.manageReservation(secondReservation.id(), "reject", owner.getEmail()).status());
    }

    @Test
    @Transactional
    void aiInventoryInsightsUseOnlyStoreFactsAndHideForecastsWithoutEnoughSaleHistory() {
        var owner = accountService.registerStoreOwner(
            "insights-owner@example.test", "InsightsOwnerPassword123", "Insights Store", "Bengaluru");
        var otherOwner = accountService.registerStoreOwner(
            "insights-other@example.test", "InsightsOtherPassword123", "Other Store", "Mysuru");
        stockService.create(
            new StockItemRequest("Owner rice", "Grocery", 2, new java.math.BigDecimal("4.25"), 0, 3, null, null, null),
            owner.getEmail());
        stockService.create(
            new StockItemRequest("Other flour", "Grocery", 12, new java.math.BigDecimal("5.25"), 0, 3, null, null, null),
            otherOwner.getEmail());

        var report = aiInventoryService.forecast(owner.getEmail());
        assertTrue(report.predictions().isEmpty());
        assertTrue(report.note().contains("three separate days"));
        var answer = aiInventoryService.answer(new com.localwarehouse.dto.AssistantRequest("Which products are low stock?"),
            owner.getEmail());
        assertTrue(answer.answer().contains("Owner rice"));
        assertTrue(!answer.answer().contains("Other flour"));
        assertEquals(false, answer.aiEnabled());
        assertEquals(1, answer.charts().size());
        assertEquals(2, answer.charts().get(0).quantity());

        var product = stockRepository.findAllByOwner_IdAndActiveTrueOrderByProductNameAsc(owner.getId()).get(0);
        for (int index = 0; index < 3; index++) {
            var entry = stockHistoryRepository.saveAndFlush(new StockHistoryEntry(
                product, owner, 10 - index * 2, 8 - index * 2,
                index == 0 ? "Sale" : "Marketplace sale test"));
            jdbcTemplate.update("update stock_history set created_at = ? where id = ?",
                Timestamp.from(Instant.now().minus(Duration.ofDays(index * 8L + 2))), entry.getId());
        }
        entityManager.clear();
        var salesReport = aiInventoryService.forecast(owner.getEmail());
        assertEquals(1, salesReport.predictions().size());
        assertEquals(6, salesReport.predictions().get(0).unitsSoldLast30Days());
        assertEquals(2, salesReport.predictions().get(0).predictedNext7Days());
        assertEquals(6, salesReport.predictions().get(0).predictedNext30Days());
    }

    @Test
    @Transactional
    void outOfStockRequestDoesNotDeductStockAndBecomesAvailableWhenStoreAddsProduct() {
        var owner = accountService.registerStoreOwner(
            "request-owner@example.test", "RequestOwnerPassword123", "Request Store", "Mysuru");
        var customer = accountService.registerCustomer(
            "request-customer@example.test", "RequestCustomerPassword123", "Mysuru");

        var request = customerCommerceService.requestProduct(
            new OutOfStockRequestPayload("Green tea", "Beverages", "Loose leaf"), customer.getEmail());
        assertEquals(OutOfStockStatus.OPEN, request.status());
        assertEquals(0, stockRepository.count());

        var product = stockService.create(
            new StockItemRequest("Green tea", "Beverages", 4, new java.math.BigDecimal("8.00"), 0, 1, null, null, null),
            owner.getEmail());
        var notified = customerCommerceService.customerProductRequests(customer.getEmail()).get(0);
        assertEquals(OutOfStockStatus.AVAILABLE, notified.status());
        assertEquals(product.id(), notified.matchedStockItemId());
        assertEquals(4, stockRepository.findById(product.id()).orElseThrow().getQuantity());
    }

    @Test
    @Transactional
    void expiredBatchStockCannotBeReservedAndFulfillmentConsumesUnexpiredBatchFirst() {
        var owner = accountService.registerStoreOwner(
            "batch-owner@example.test", "BatchOwnerPassword123", "Batch Store", "Chennai");
        var customer = accountService.registerCustomer(
            "batch-customer@example.test", "BatchCustomerPassword123", "Chennai");
        var product = stockService.create(
            new StockItemRequest("Yogurt", "Dairy", 5, new java.math.BigDecimal("4.00"), 0, 1, null, null, null),
            owner.getEmail());

        productBatchService.replace(product.id(), java.util.List.of(
            new ProductBatchInput("OLD-1", java.time.LocalDate.now().minusDays(40),
                java.time.LocalDate.now().minusDays(1), 2),
            new ProductBatchInput("NEW-1", java.time.LocalDate.now().minusDays(5),
                java.time.LocalDate.now().plusDays(20), 3)), owner.getEmail());

        assertEquals(3, productBatchService.sellableQuantity(stockRepository.findById(product.id()).orElseThrow()));
        assertThrows(IllegalArgumentException.class, () -> customerCommerceService.reserve(
            new ProductReservationRequest(product.id(), 4), customer.getEmail()));
        var reservation = customerCommerceService.reserve(
            new ProductReservationRequest(product.id(), 2), customer.getEmail());
        customerCommerceService.manageReservation(reservation.id(), "approve", owner.getEmail());
        customerCommerceService.manageReservation(reservation.id(), "fulfill", owner.getEmail());

        var remainingBatches = productBatchService.list(product.id(), owner.getEmail());
        assertEquals(2, remainingBatches.get(0).quantity());
        assertEquals(1, remainingBatches.get(1).quantity());
        assertEquals(3, stockRepository.findById(product.id()).orElseThrow().getQuantity());
    }

    @Test
    @Transactional
    void trackedStockUpdatesAddBatchesAndDecreaseByEarliestExpiry() {
        var owner = accountService.registerStoreOwner(
            "tracked-update-owner@example.test", "TrackedUpdatePassword123", "Tracked Update Store", "Chennai");
        var product = stockService.create(
            new StockItemRequest("Tracked oats", "Grocery", 3, new java.math.BigDecimal("4.00"), 0, 1, null, null, null),
            owner.getEmail());
        var firstExpiry = java.time.LocalDate.now().plusDays(10);
        productBatchService.replace(product.id(), java.util.List.of(
            new ProductBatchInput("OATS-OLD", java.time.LocalDate.now().minusDays(5), firstExpiry, 3)),
            owner.getEmail());

        var beforeUpdate = stockService.all(null, null, owner.getEmail()).get(0);
        assertEquals(1, beforeUpdate.batches().size());
        assertEquals(firstExpiry, beforeUpdate.batches().get(0).expiresOn());

        var addedStock = new StockItemRequest(
            "Tracked oats", "Grocery", 5, new java.math.BigDecimal("4.00"), 0, 1, null, null, null,
            new StockBatchDetails("OATS-NEW", java.time.LocalDate.now(),
                java.time.LocalDate.now().plusDays(20)));
        stockService.update(product.id(), addedStock, owner.getEmail());
        var reducedStock = new StockItemRequest(
            "Tracked oats", "Grocery", 3, new java.math.BigDecimal("4.00"), 0, 1, null, null, null);
        stockService.update(product.id(), reducedStock, owner.getEmail());

        var afterUpdate = stockService.all(null, null, owner.getEmail()).get(0);
        assertEquals(3, afterUpdate.quantity());
        assertEquals(2, afterUpdate.batches().size());
        assertEquals(1, afterUpdate.batches().get(0).quantity());
        assertEquals(2, afterUpdate.batches().get(1).quantity());
    }

    @Test
    @Transactional
    void trackedStockIncreaseRequiresBatchDetails() {
        var owner = accountService.registerStoreOwner(
            "tracked-required-owner@example.test", "TrackedRequiredPassword123", "Tracked Required Store", "Chennai");
        var product = stockService.create(
            new StockItemRequest("Tracked rice", "Grocery", 2, new java.math.BigDecimal("4.00"), 0, 1, null, null, null),
            owner.getEmail());
        productBatchService.replace(product.id(), java.util.List.of(
            new ProductBatchInput("RICE-OLD", java.time.LocalDate.now().minusDays(5),
                java.time.LocalDate.now().plusDays(10), 2)), owner.getEmail());
        var request = new StockItemRequest(
            "Tracked rice", "Grocery", 3, new java.math.BigDecimal("4.00"), 0, 1, null, null, null);

        assertThrows(IllegalArgumentException.class,
            () -> stockService.update(product.id(), request, owner.getEmail()));
    }

    @Test
    @Transactional
    void marketplaceOrderConfirmationCreatesInvoiceAndVerifiedPaymentsPostPrivateLedgerEntries() {
        var seller = accountService.registerStoreOwner(
            "seller@example.test", "SellerStorePassword123", "Seller Store", "Bengaluru");
        var buyer = accountService.registerStoreOwner(
            "buyer@example.test", "BuyerStorePassword123", "Buyer Store", "Bengaluru");
        var otherCity = accountService.registerStoreOwner(
            "other-city@example.test", "OtherCityPassword123", "Other City Store", "Mysuru");

        var listing = stockService.create(
            new StockItemRequest("Extra flour", "Groceries", 10, new java.math.BigDecimal("12.50"), 6, 4, null, null, null),
            seller.getEmail());
        var remoteListing = stockService.create(
            new StockItemRequest("Extra flour", "Groceries", 7, new java.math.BigDecimal("13.00"), 2, 3, null, null, null),
            otherCity.getEmail());

        assertEquals(1, marketplaceService.listings(null, buyer.getEmail()).size());
        assertEquals(0, marketplaceService.listings(null, seller.getEmail()).size());
        assertEquals(0, marketplaceService.listings(null, otherCity.getEmail()).size());
        assertEquals(1, stockService.myExtraStock(seller.getEmail()).size());
        var closedListing = stockService.setMarketplaceOpen(listing.id(), false, seller.getEmail());
        assertEquals(false, closedListing.marketplaceOpen());
        assertEquals(0, marketplaceService.listings(null, buyer.getEmail()).size());
        assertThrows(IllegalArgumentException.class,
            () -> marketplaceOrderService.placeOrder(remoteListing.id(),
                new MarketplaceOrderRequest(1), buyer.getEmail()));
        assertThrows(IllegalArgumentException.class,
            () -> marketplaceOrderService.placeOrder(listing.id(),
                new MarketplaceOrderRequest(1), buyer.getEmail()));
        assertEquals(true, stockService.setMarketplaceOpen(listing.id(), true, seller.getEmail()).marketplaceOpen());
        assertEquals(1, marketplaceService.listings(null, buyer.getEmail()).size());

        var order = marketplaceOrderService.placeOrder(
            listing.id(), new MarketplaceOrderRequest(3), buyer.getEmail());
        assertEquals(OrderStatus.REQUESTED, order.status());
        assertEquals(3, stockService.all(null, null, seller.getEmail()).get(0).marketplaceQuantity());
        assertThrows(AccessDeniedException.class,
            () -> marketplaceOrderService.confirm(order.id(), buyer.getEmail()));

        stockService.setMarketplaceOpen(listing.id(), false, seller.getEmail());
        assertEquals(0, marketplaceService.listings(null, buyer.getEmail()).size());
        var confirmed = marketplaceOrderService.confirm(order.id(), seller.getEmail());
        assertEquals(OrderStatus.CONFIRMED, confirmed.status());
        assertTrue(confirmed.invoiceNumber().startsWith("INV-"));
        assertEquals(new java.math.BigDecimal("37.50"), confirmed.total());
        assertEquals(7, stockRepository.findById(listing.id()).orElseThrow().getQuantity());
        assertEquals(1, marketplaceOrderService.invoices(buyer.getEmail()).size());
        assertEquals(1, ledgerEntries.findAllByStore_IdOrderByCreatedAtDesc(seller.getId()).size());
        assertEquals(1, ledgerEntries.findAllByStore_IdOrderByCreatedAtDesc(buyer.getId()).size());

        var payment = marketplaceOrderService.recordPayment(order.id(),
            new PaymentRequest(new java.math.BigDecimal("20.00"), PaymentMethod.UPI, "UPI-REF-01"),
            buyer.getEmail());
        assertEquals(com.localwarehouse.model.PaymentStatus.PENDING, payment.status());
        assertEquals(1, ledgerEntries.findAllByStore_IdOrderByCreatedAtDesc(buyer.getId()).size());

        var accepted = marketplaceOrderService.confirmPayment(order.id(), payment.id(), seller.getEmail());
        assertEquals(com.localwarehouse.model.PaymentStatus.CONFIRMED, accepted.status());
        var buyerLedger = ledgerEntries.findAllByStore_IdOrderByCreatedAtDesc(buyer.getId());
        var sellerLedger = ledgerEntries.findAllByStore_IdOrderByCreatedAtDesc(seller.getId());
        assertEquals(2, buyerLedger.size());
        assertEquals(2, sellerLedger.size());
        assertTrue(buyerLedger.stream().anyMatch(entry -> entry.getDirection() == LedgerDirection.DEBIT));
        assertTrue(buyerLedger.stream().anyMatch(entry -> entry.getDirection() == LedgerDirection.CREDIT));
        assertEquals(new java.math.BigDecimal("17.50"),
            marketplaceOrderService.orders(buyer.getEmail()).get(0).outstanding());
        assertEquals(1, marketplaceOrders.findAllByBuyer_IdOrSeller_IdOrderByCreatedAtDesc(
            buyer.getId(), buyer.getId()).size());
    }

    @Test
    @Transactional
    void rejectingAnOrderRestoresItsReservedMarketplaceQuantity() {
        var seller = accountService.registerStoreOwner(
            "seller-reject@example.test", "SellerRejectPassword123", "Reject Seller", "Bengaluru");
        var buyer = accountService.registerStoreOwner(
            "buyer-reject@example.test", "BuyerRejectPassword123", "Reject Buyer", "Bengaluru");
        var listing = stockService.create(
            new StockItemRequest("Extra soap", "Home", 5, new java.math.BigDecimal("3.00"), 2, 5, null, null, null),
            seller.getEmail());

        var order = marketplaceOrderService.placeOrder(
            listing.id(), new MarketplaceOrderRequest(2), buyer.getEmail());
        marketplaceOrderService.reject(order.id(), seller.getEmail());

        assertEquals(2, stockRepository.findById(listing.id()).orElseThrow().getMarketplaceQuantity());
        assertEquals(OrderStatus.REJECTED, marketplaceOrderService.orders(buyer.getEmail()).get(0).status());
        assertEquals(0, marketplaceOrderService.invoices(buyer.getEmail()).size());
    }
}
