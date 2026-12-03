package com.dorm.informationsystem.service;

import com.dorm.informationsystem.dto.InfoDtos.*;
import com.dorm.informationsystem.entity.InfoItem;
import com.dorm.informationsystem.repository.InfoItemRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;

/** General information and rules of the dorm: one list, in the order the items were added. */
@Service
@RequiredArgsConstructor
public class InfoService {

    private final InfoItemRepository repository;

    @Transactional(readOnly = true)
    public List<InfoItemResponse> list() {
        List<InfoItemResponse> items = new ArrayList<>();
        for (InfoItem i : repository.findAllByOrderByIdAsc()) items.add(toResponse(i));
        return items;
    }

    @Transactional
    public InfoItemResponse create(InfoForm f) {
        InfoItem i = new InfoItem();
        apply(i, f);
        repository.save(i);
        return toResponse(i);
    }

    @Transactional
    public InfoItemResponse update(Long id, InfoForm f) {
        InfoItem i = find(id);
        apply(i, f);
        return toResponse(i);
    }

    @Transactional
    public void delete(Long id) {
        repository.delete(find(id));
    }

    private void apply(InfoItem i, InfoForm f) {
        if (f.title().isBlank() || f.body().isBlank()) {
            throw new IllegalArgumentException("Title and text are required.");
        }
        i.setTitle(f.title().trim());
        i.setBody(f.body().trim());
        i.setUpdatedAt(LocalDateTime.now());
    }

    private InfoItem find(Long id) {
        return repository.findById(id).orElseThrow(() -> new NoSuchElementException("Item not found."));
    }

    private InfoItemResponse toResponse(InfoItem i) {
        return new InfoItemResponse(i.getId(), i.getTitle(), i.getBody(), i.getUpdatedAt());
    }
}
