package com.niteshmishra.payflow.service;

import com.niteshmishra.payflow.dto.PaymentRequestDto;
import com.niteshmishra.payflow.dto.PaymentResponseDto;
import com.niteshmishra.payflow.entity.*;
import com.niteshmishra.payflow.exception.MerchantNotFoundException;
import com.niteshmishra.payflow.mapper.TransactionMapper;
import com.niteshmishra.payflow.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PaymentServiceTest {

    @Mock
    private TransactionRepository transactionRepository;

    @Mock
    private MerchantRepository merchantRepository;

    @Mock
    private WalletRepository walletRepository;

    @Mock
    private LedgerEntryRepository ledgerEntryRepository;

    @Mock
    private WebhookEventRepository webhookEventRepository;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @Mock
    private TransactionMapper transactionMapper;

    @InjectMocks
    private PaymentService paymentService;

    private PaymentRequestDto request;
    private Merchant merchant;

    @BeforeEach
    void setUp() {
        request = new PaymentRequestDto();
        request.setAmount(BigDecimal.valueOf(500));
        request.setCurrency("INR");
        request.setIdempotencyKey("test_key_001");

        merchant = new Merchant();
        merchant.setId(1L);
        merchant.setName("Test Merchant");
    }

    @Test
    void createPayment_whenIdempotencyKeyAlreadyExists_returnsExistingTransactionWithoutCreatingNew() {
        Transaction existingTransaction = new Transaction();
        existingTransaction.setId(99L);
        existingTransaction.setIdempotencyKey("test_key_001");

        PaymentResponseDto expectedResponse = new PaymentResponseDto();
        expectedResponse.setId(99L);

        when(transactionRepository.findByIdempotencyKey("test_key_001"))
                .thenReturn(Optional.of(existingTransaction));
        when(transactionMapper.toResponseDto(existingTransaction))
                .thenReturn(expectedResponse);

        PaymentResponseDto result = paymentService.createPayment(request, 1L);

        assertThat(result.getId()).isEqualTo(99L);
        verify(transactionRepository, never()).save(any());
        verify(merchantRepository, never()).findById(any());
    }

    @Test
    void createPayment_whenMerchantDoesNotExist_throwsMerchantNotFoundException() {
        when(transactionRepository.findByIdempotencyKey("test_key_001"))
                .thenReturn(Optional.empty());
        when(merchantRepository.findById(1L))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> paymentService.createPayment(request, 1L))
                .isInstanceOf(MerchantNotFoundException.class)
                .hasMessageContaining("No merchant found with id 1");

        verify(transactionRepository, never()).save(any());
    }

    @Test
    void createPayment_whenConcurrentDuplicateKeyInsertOccurs_returnsWinningTransaction() {
        Transaction winningTransaction = new Transaction();
        winningTransaction.setId(50L);
        winningTransaction.setIdempotencyKey("test_key_001");

        PaymentResponseDto expectedResponse = new PaymentResponseDto();
        expectedResponse.setId(50L);

        when(transactionRepository.findByIdempotencyKey("test_key_001"))
                .thenReturn(Optional.empty())
                .thenReturn(Optional.of(winningTransaction));
        when(merchantRepository.findById(1L))
                .thenReturn(Optional.of(merchant));
        when(transactionRepository.save(any(Transaction.class)))
                .thenThrow(new org.springframework.dao.DataIntegrityViolationException("duplicate key"));
        when(transactionMapper.toResponseDto(winningTransaction))
                .thenReturn(expectedResponse);

        PaymentResponseDto result = paymentService.createPayment(request, 1L);

        assertThat(result.getId()).isEqualTo(50L);
        verify(transactionRepository, times(2)).findByIdempotencyKey("test_key_001");
    }

    @Test
    void createPayment_whenValidNewPayment_createsLedgerEntriesAndCreditsWallet() {
        Transaction savedTransaction = new Transaction();
        savedTransaction.setId(10L);
        savedTransaction.setMerchant(merchant);
        savedTransaction.setAmount(BigDecimal.valueOf(500));
        savedTransaction.setStatus(TransactionStatus.CREATED);

        Wallet wallet = new Wallet();
        wallet.setId(1L);
        wallet.setBalance(BigDecimal.valueOf(1000));

        PaymentResponseDto expectedResponse = new PaymentResponseDto();
        expectedResponse.setId(10L);
        expectedResponse.setStatus(TransactionStatus.SUCCESS);

        when(transactionRepository.findByIdempotencyKey("test_key_001"))
                .thenReturn(Optional.empty());
        when(merchantRepository.findById(1L))
                .thenReturn(Optional.of(merchant));
        when(transactionRepository.save(any(Transaction.class)))
                .thenReturn(savedTransaction);
        when(walletRepository.findByMerchantIdForUpdate(1L))
                .thenReturn(Optional.of(wallet));
        when(webhookEventRepository.save(any(WebhookEvent.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(transactionMapper.toResponseDto(any(Transaction.class)))
                .thenReturn(expectedResponse);

        PaymentResponseDto result = paymentService.createPayment(request, 1L);

        assertThat(result.getId()).isEqualTo(10L);
        assertThat(result.getStatus()).isEqualTo(TransactionStatus.SUCCESS);

        verify(ledgerEntryRepository, times(2)).save(any(LedgerEntry.class));
        verify(walletRepository).save(argThat(w -> w.getBalance().compareTo(BigDecimal.valueOf(1500)) == 0));
        verify(eventPublisher).publishEvent(any(WebhookEventCreatedEvent.class));
    }
}