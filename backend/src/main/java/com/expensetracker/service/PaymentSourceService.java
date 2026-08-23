package com.expensetracker.service;

import com.expensetracker.dto.request.PaymentSourceRequest;
import com.expensetracker.dto.response.PaymentSourceResponse;
import com.expensetracker.entity.PaymentSource;
import com.expensetracker.exception.BadRequestException;
import com.expensetracker.exception.ResourceNotFoundException;
import com.expensetracker.mapper.EntityMapper;
import com.expensetracker.repository.PaymentSourceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class PaymentSourceService {

    private final PaymentSourceRepository paymentSourceRepository;

    @Transactional(readOnly = true)
    public List<PaymentSourceResponse> list() {
        return paymentSourceRepository.findAll().stream()
                .sorted(Comparator.comparing(PaymentSource::getName, String.CASE_INSENSITIVE_ORDER))
                .map(EntityMapper::toResponse)
                .toList();
    }

    public PaymentSourceResponse create(PaymentSourceRequest req) {
        String name = req.getName() == null ? "" : req.getName().trim();
        if (name.isEmpty()) {
            throw new BadRequestException("Payment source name is required.");
        }
        paymentSourceRepository.findByNameIgnoreCase(name).ifPresent(existing -> {
            throw new BadRequestException("A payment source called \"" + existing.getName() + "\" already exists.");
        });

        PaymentSource source = PaymentSource.builder()
                .name(name)
                .active(req.getActive() == null || req.getActive())
                .build();
        return EntityMapper.toResponse(paymentSourceRepository.save(source));
    }

    public PaymentSourceResponse update(Long id, PaymentSourceRequest req) {
        PaymentSource source = paymentSourceRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Payment source not found: " + id));
        if (req.getName() != null && !req.getName().isBlank()) {
            source.setName(req.getName().trim());
        }
        if (req.getActive() != null) source.setActive(req.getActive());
        return EntityMapper.toResponse(paymentSourceRepository.save(source));
    }

    /**
     * Transactions store the payment source as free text rather than a foreign
     * key, so deleting one only removes it from the picker - historical
     * transactions keep the label they were saved with.
     */
    public void delete(Long id) {
        if (!paymentSourceRepository.existsById(id)) {
            throw new ResourceNotFoundException("Payment source not found: " + id);
        }
        paymentSourceRepository.deleteById(id);
    }
}
