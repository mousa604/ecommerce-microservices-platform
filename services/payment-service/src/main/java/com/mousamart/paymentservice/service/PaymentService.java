package com.mousamart.paymentservice.service;

import com.mousamart.paymentservice.client.OrderClient;
import com.mousamart.paymentservice.dto.PaymentDtos.*;
import com.mousamart.paymentservice.entity.*;
import com.mousamart.paymentservice.repository.*;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.client.RestClientException;

import java.util.List;

@Service
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final PaymentAttemptRepository attemptRepository;
    private final OrderClient orderClient;
    private final String provider;

    public PaymentService(
            PaymentRepository paymentRepository,
            PaymentAttemptRepository attemptRepository,
            OrderClient orderClient,
            @Value("${app.payment.provider:MOCK}") String provider) {

        this.paymentRepository = paymentRepository;
        this.attemptRepository = attemptRepository;
        this.orderClient = orderClient;
        this.provider = provider;
    }

    // Called by Order Service after inventory reservation.
    @Transactional
    public PaymentResponse createPayment(CreatePaymentRequest request) {

        var existing = paymentRepository.findByOrderId(request.orderId());

        if (existing.isPresent()) {

            Payment payment = existing.get();

            if (!payment.getAccountId().equals(request.accountId()) ||
                    payment.getAmount().compareTo(request.amount()) != 0 ||
                    !payment.getCurrency().equalsIgnoreCase(request.currency())) {

                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Payment already exists with different order details"
                );
            }

            return mapToResponse(payment);
        }

        Payment payment = new Payment(
                request.orderId(),
                request.accountId(),
                request.amount(),
                request.currency().toUpperCase(),
                provider
        );

        PaymentAttempt attempt = new PaymentAttempt(
                1,
                provider,
                request.amount(),
                request.currency().toUpperCase(),
                "PAYMENT-" + request.orderId() + "-ATTEMPT-1"
        );

        payment.addAttempt(attempt);

        Payment saved = paymentRepository.saveAndFlush(payment);

        return mapToResponse(saved);
    }

    // Customer can only read their own payment.
    @Transactional(readOnly = true)
    public PaymentResponse getMyPayment(
            Long orderId,
            String accountId) {

        Payment payment = paymentRepository
                .findByOrderIdAndAccountId(orderId, accountId)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Payment not found"
                        )
                );

        return mapToResponse(payment);
    }

    // Internal simulated provider callback.
    @Transactional(noRollbackFor = ResponseStatusException.class)
    public PaymentResponse processProviderResult(
            Long paymentId,
            MockPaymentResultRequest request) {

        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Payment not found"
                        )
                );

        PaymentAttempt attempt = payment.getAttempts()
                .stream()
                .filter(item -> item.getAttemptNumber() ==
                        payment.getAttempts().stream()
                                .mapToInt(PaymentAttempt::getAttemptNumber)
                                .max()
                                .orElse(1))
                .findFirst()
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Payment attempt not found"
                        )
                );

        PaymentStatus newPaymentStatus;
        PaymentAttemptStatus newAttemptStatus;
        PaymentResult result = request.status();

        switch (result) {

            case SUCCESS -> {
                newPaymentStatus = PaymentStatus.SUCCESS;
                newAttemptStatus = PaymentAttemptStatus.SUCCESS;
            }

            case FAILED -> {
                newPaymentStatus = PaymentStatus.FAILED;
                newAttemptStatus = PaymentAttemptStatus.FAILED;
            }

            case UNKNOWN -> {
                newPaymentStatus = PaymentStatus.UNKNOWN;
                newAttemptStatus = PaymentAttemptStatus.UNKNOWN;
            }

            default -> throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Unsupported payment result"
            );
        }

        // Do not allow a conflicting final result.
        if (payment.getStatus() == PaymentStatus.SUCCESS ||
                payment.getStatus() == PaymentStatus.FAILED) {

            if (payment.getStatus() != newPaymentStatus) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Payment already has a different final result"
                );
            }

            // Same result: continue to notify Order Service again.
        } else {

            attempt.complete(
                    newAttemptStatus,
                    request.providerReference(),
                    request.failureReason()
            );

            payment.updateStatus(newPaymentStatus);
        }

        // UNKNOWN can later be resolved to SUCCESS or FAILED.
        attempt.complete(
                newAttemptStatus,
                request.providerReference(),
                request.failureReason()
        );

        payment.updateStatus(newPaymentStatus);

        Payment saved = paymentRepository.saveAndFlush(payment);

        // Notify Order Service.
        try {

            orderClient.sendPaymentResult(
                    saved.getOrderId(),
                    new OrderPaymentResultRequest(
                            result,
                            request.providerReference(),
                            request.failureReason()
                    )
            );

        } catch (RestClientException exception) {

            // Payment result is stored, but Order notification needs reconciliation.
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Payment result saved, but Order Service notification failed"
            );
        }

        return mapToResponse(saved);
    }

    private PaymentResponse mapToResponse(Payment payment) {

        List<PaymentAttemptResponse> attempts =
                payment.getAttempts()
                        .stream()
                        .map(attempt ->
                                new PaymentAttemptResponse(
                                        attempt.getId(),
                                        attempt.getAttemptNumber(),
                                        attempt.getProvider(),
                                        attempt.getProviderReference(),
                                        attempt.getAmount(),
                                        attempt.getCurrency(),
                                        attempt.getStatus(),
                                        attempt.getFailureReason(),
                                        attempt.getCreatedAt()
                                )
                        )
                        .toList();

        return new PaymentResponse(
                payment.getId(),
                payment.getOrderId(),
                payment.getAmount(),
                payment.getCurrency(),
                payment.getStatus(),
                payment.getProvider(),
                attempts,
                payment.getCreatedAt(),
                payment.getUpdatedAt()
        );
    }
}