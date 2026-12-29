package com.goa.goa_cruise_booking.service;

import com.goa.goa_cruise_booking.entity.FAQ;
import com.goa.goa_cruise_booking.repository.FaqRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class FaqService {

    private final FaqRepository faqRepository;

    /**
     * Matches user text against comma-separated FAQ keywords using case-insensitive substring matching,
     * preferring the longest matching keyword phrase.
     */
    public Optional<String> findBestAnswer(String userMessage) {
        if (userMessage == null || userMessage.isBlank()) {
            return Optional.empty();
        }
        String normalized = userMessage.toLowerCase().trim();

        FAQ bestMatch = null;
        int bestKeywordLength = 0;

        for (FAQ faq : faqRepository.findByActiveTrueOrderByIdAsc()) {
            if (faq.getKeywords() == null) {
                continue;
            }
            int matchLen = Arrays.stream(faq.getKeywords().split(","))
                    .map(String::trim)
                    .map(String::toLowerCase)
                    .filter(k -> !k.isEmpty() && normalized.contains(k))
                    .mapToInt(String::length)
                    .max()
                    .orElse(0);

            if (matchLen > bestKeywordLength) {
                bestKeywordLength = matchLen;
                bestMatch = faq;
            }
        }

        return Optional.ofNullable(bestMatch).map(FAQ::getAnswer);
    }
}
