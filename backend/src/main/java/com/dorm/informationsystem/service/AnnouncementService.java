package com.dorm.informationsystem.service;

import com.dorm.informationsystem.dto.AnnouncementDtos.*;
import com.dorm.informationsystem.dto.PageResult;
import com.dorm.informationsystem.entity.Announcement;
import com.dorm.informationsystem.repository.AnnouncementRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;

/** Announcements: a title and a text, newest first. Students see the latest ones. */
@Service
@RequiredArgsConstructor
public class AnnouncementService {

    private static final int STUDENT_LIMIT = 50;
    private static final Sort NEWEST_FIRST = Sort.by(Sort.Direction.DESC, "createdAt", "id");

    private final AnnouncementRepository repository;

    @Transactional(readOnly = true)
    public PageResult<AnnouncementItem> list(int page, int size) {
        int s = Math.min(Math.max(size, 1), 100);
        Page<Announcement> result = repository.findAll(PageRequest.of(Math.max(page, 0), s, NEWEST_FIRST));
        List<AnnouncementItem> items = new ArrayList<>();
        for (Announcement a : result.getContent()) items.add(toItem(a));
        return new PageResult<>(items, result.getTotalElements(), result.getNumber(), s);
    }

    @Transactional(readOnly = true)
    public List<StudentAnnouncement> forStudents() {
        List<StudentAnnouncement> items = new ArrayList<>();
        for (Announcement a : repository.findAll(PageRequest.of(0, STUDENT_LIMIT, NEWEST_FIRST)).getContent()) {
            items.add(new StudentAnnouncement(a.getId(), a.getTitle(), a.getBody(), a.getCreatedAt()));
        }
        return items;
    }

    @Transactional
    public AnnouncementItem create(AnnouncementForm f, String actor) {
        Announcement a = new Announcement();
        a.setCreatedBy(actor);
        apply(a, f);
        repository.save(a);
        return toItem(a);
    }

    @Transactional
    public AnnouncementItem update(Long id, AnnouncementForm f) {
        Announcement a = find(id);
        apply(a, f);
        return toItem(a);
    }

    @Transactional
    public void delete(Long id) {
        repository.delete(find(id));
    }

    private void apply(Announcement a, AnnouncementForm f) {
        if (f.title().isBlank() || f.body().isBlank()) {
            throw new IllegalArgumentException("Title and text are required.");
        }
        a.setTitle(f.title().trim());
        a.setBody(f.body().trim());
        a.setUpdatedAt(LocalDateTime.now());
    }

    private Announcement find(Long id) {
        return repository.findById(id).orElseThrow(() -> new NoSuchElementException("Announcement not found."));
    }

    private AnnouncementItem toItem(Announcement a) {
        return new AnnouncementItem(a.getId(), a.getTitle(), a.getBody(), a.getCreatedAt(), a.getUpdatedAt(),
                a.getCreatedBy());
    }
}
