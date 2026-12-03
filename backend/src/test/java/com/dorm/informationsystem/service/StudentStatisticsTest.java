package com.dorm.informationsystem.service;

import com.dorm.informationsystem.dto.StatisticsDtos.StudentCounts;
import com.dorm.informationsystem.entity.Gender;
import com.dorm.informationsystem.entity.StudentStatus;
import com.dorm.informationsystem.repository.RentInstallmentRepository;
import com.dorm.informationsystem.repository.StudentRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

/** Student numbers on the Statistics page: by stay status and gender. */
@ExtendWith(MockitoExtension.class)
class StudentStatisticsTest {

    @Mock RentInstallmentRepository installmentRepository;
    @Mock StudentRepository studentRepository;

    @Test
    void countsAreGroupedByStatusAndGender() {
        // what the database returns: [status, gender, count]
        when(studentRepository.countByStatusAndGender()).thenReturn(List.of(
                new Object[]{StudentStatus.ACTIVE, Gender.FEMALE, 12L},
                new Object[]{StudentStatus.ACTIVE, Gender.MALE, 9L},
                new Object[]{StudentStatus.PROSPECT, Gender.FEMALE, 3L},
                new Object[]{StudentStatus.PROSPECT, null, 2L},
                new Object[]{StudentStatus.FORMER, Gender.MALE, 5L}));

        StudentCounts c = new StatisticsService(installmentRepository, studentRepository).students();

        assertEquals(31, c.all().total());
        assertEquals(15, c.all().female());
        assertEquals(14, c.all().male());
        assertEquals(2, c.all().genderNotSet());

        assertEquals(21, c.active().total());
        assertEquals(12, c.active().female());
        assertEquals(9, c.active().male());

        assertEquals(5, c.prospect().total());
        assertEquals(2, c.prospect().genderNotSet());

        assertEquals(5, c.former().total());
        assertEquals(0, c.former().female());
        assertEquals(5, c.former().male());
    }

    @Test
    void noStudentsGivesZeros() {
        when(studentRepository.countByStatusAndGender()).thenReturn(List.of());
        StudentCounts c = new StatisticsService(installmentRepository, studentRepository).students();
        assertEquals(0, c.all().total());
        assertEquals(0, c.active().female());
    }
}
