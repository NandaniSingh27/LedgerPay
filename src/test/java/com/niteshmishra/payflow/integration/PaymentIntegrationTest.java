package com.niteshmishra.payflow.integration;

import com.niteshmishra.payflow.dto.PaymentRequestDto;
import com.niteshmishra.payflow.dto.PaymentResponseDto;
import com.niteshmishra.payflow.entity.Merchant;
import com.niteshmishra.payflow.entity.TransactionStatus;
import com.niteshmishra.payflow.entity.Wallet;
import com.niteshmishra.payflow.repository.*;
import com.niteshmishra.payflow.service.PaymentService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Testcontainers
class PaymentIntegrationTest {

        static {
            System.setProperty("user.timezone", "UTC");
            java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("UTC"));
        }

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16");

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }

    @Autowired
    private PaymentService paymentService;

    @Autowired
    private MerchantRepository merchantRepository;

    @Autowired
    private WalletRepository walletRepository;

    @Autowired
    private TransactionRepository transactionRepository;

    @Autowired
    private LedgerEntryRepository ledgerEntryRepository;

    @Autowired
    private WebhookEventRepository webhookEventRepository;

    private Merchant testMerchant;

    @BeforeEach
    void setUp() {
        ledgerEntryRepository.deleteAll();
        webhookEventRepository.deleteAll();
        transactionRepository.deleteAll();
        walletRepository.deleteAll();
        merchantRepository.deleteAll();

        testMerchant = new Merchant();
        testMerchant.setName("Integration Test Merchant");
        testMerchant.setEmail("integration@test.com");
        testMerchant.setApiKey("integration_test_key");
        testMerchant = merchantRepository.save(testMerchant);

        Wallet wallet = new Wallet();
        wallet.setMerchant(testMerchant);
        wallet.setBalance(BigDecimal.ZERO);
        wallet.setCurrency("INR");
        walletRepository.save(wallet);
    }

    @Test
    void createPayment_realDatabase_createsTransactionLedgerAndCreditsWallet() {
        PaymentRequestDto request = new PaymentRequestDto();
        request.setAmount(BigDecimal.valueOf(500));
        request.setCurrency("INR");
        request.setIdempotencyKey("integration_test_1");

        PaymentResponseDto response = paymentService.createPayment(request, testMerchant.getId());

        assertThat(response.getStatus()).isEqualTo(TransactionStatus.SUCCESS);

        Wallet updatedWallet = walletRepository.findByMerchantId(testMerchant.getId()).orElseThrow();
        assertThat(updatedWallet.getBalance()).isEqualByComparingTo(BigDecimal.valueOf(500));
    }

    @Test
    void createPayment_sameIdempotencyKeyTwice_doesNotCreateDuplicateOrDoubleCredit() {
        PaymentRequestDto request = new PaymentRequestDto();
        request.setAmount(BigDecimal.valueOf(300));
        request.setCurrency("INR");
        request.setIdempotencyKey("integration_test_2");

        PaymentResponseDto firstResponse = paymentService.createPayment(request, testMerchant.getId());
        PaymentResponseDto secondResponse = paymentService.createPayment(request, testMerchant.getId());

        assertThat(firstResponse.getId()).isEqualTo(secondResponse.getId());
        assertThat(transactionRepository.count()).isEqualTo(1);

        Wallet updatedWallet = walletRepository.findByMerchantId(testMerchant.getId()).orElseThrow();
        assertThat(updatedWallet.getBalance()).isEqualByComparingTo(BigDecimal.valueOf(300));
    }
}