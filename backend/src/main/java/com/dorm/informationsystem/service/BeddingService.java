package com.dorm.informationsystem.service;

import com.dorm.informationsystem.dto.BeddingDtos.*;
import com.dorm.informationsystem.dto.PageResult;
import com.dorm.informationsystem.entity.BeddingChange;
import com.dorm.informationsystem.repository.BeddingChangeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.*;

/** Bedding change dates. A date always applies to the whole dormitory. */
@Service
@RequiredArgsConstructor
public class BeddingService {

    private final BeddingChangeRepository repository;

    // ---------- manager ----------

    @Transactional(readOnly = true)
    public PageResult<BeddingItem> list(When when, int page, int size) {
        int s = Math.min(Math.max(size, 1), 100);
        int p = Math.max(page, 0);
        LocalDate today = LocalDate.now();
        Page<BeddingChange> result = when == When.UPCOMING
                ? repository.findByChangeDateGreaterThanEqual(today, PageRequest.of(p, s, Sort.by("changeDate", "id")))
                : repository.findByChangeDateLessThan(today,
                PageRequest.of(p, s, Sort.by(Sort.Direction.DESC, "changeDate", "id")));
        List<BeddingItem> items = new ArrayList<>();
        for (BeddingChange b : result.getContent()) items.add(toItem(b));
        return new PageResult<>(items,
                result.getTotalElements(), result.getNumber(), s);
    }

    @Transactional
    public BeddingItem create(BeddingForm f) {
        if (repository.existsByChangeDate(f.date())) {
            throw new IllegalArgumentException("This date is already registered.");
        }
        BeddingChange b = new BeddingChange();
        b.setChangeDate(f.date());
        b.setNote(cleanNote(f.note()));
        repository.save(b);
        return toItem(b);
    }

    @Transactional
    public BeddingItem update(Long id, BeddingForm f) {
        BeddingChange b = find(id);
        if (repository.existsByChangeDateAndIdNot(f.date(), id)) {
            throw new IllegalArgumentException("This date is already registered.");
        }
        b.setChangeDate(f.date());
        b.setNote(cleanNote(f.note()));
        return toItem(b);
    }

    @Transactional
    public void delete(Long id) {
        repository.delete(find(id));
    }

    // ---------- student ----------

    /** Every student sees all upcoming bedding change dates. */
    @Transactional(readOnly = true)
    public List<StudentBeddingItem> upcomingForStudents() {
        List<StudentBeddingItem> items = new ArrayList<>();
        for (BeddingChange b : repository.findByChangeDateGreaterThanEqualOrderByChangeDateAsc(LocalDate.now())) {
            items.add(toStudentItem(b));
        }
        return items;
    }

    // ---------- helpers ----------

    private String cleanNote(String note) {
        return note == null || note.isBlank() ? null : note.trim();
    }

    private BeddingChange find(Long id) {
        return repository.findById(id).orElseThrow(() -> new NoSuchElementException("Bedding date not found."));
    }

    private BeddingItem toItem(BeddingChange b) {
        return new BeddingItem(b.getId(), b.getChangeDate(), b.getNote());
    }

    private StudentBeddingItem toStudentItem(BeddingChange b) {
        return new StudentBeddingItem(b.getChangeDate(), b.getNote());
    }
}
