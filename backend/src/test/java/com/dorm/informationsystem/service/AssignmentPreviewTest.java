package com.dorm.informationsystem.service;

import com.dorm.informationsystem.dto.AssignmentDtos.PreviewRequest;
import com.dorm.informationsystem.dto.AssignmentDtos.PreviewResponse;
import com.dorm.informationsystem.entity.*;
import com.dorm.informationsystem.repository.ContractRepository;
import com.dorm.informationsystem.repository.HousingRequestRepository;
import com.dorm.informationsystem.repository.RoomRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;

/** The preview must not place a student who already has a contract in the requested dates. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AssignmentPreviewTest {

    @Mock HousingRequestRepository requestRepository;
    @Mock RoomRepository roomRepository;
    @Mock ContractRepository contractRepository;
    @Mock ContractService contractService;

    private static final LocalDate START = LocalDate.of(2027, 9, 1);
    private static final LocalDate END = LocalDate.of(2028, 6, 30);

    private HousingRequest request(long id, String first) {
        Student s = new Student();
        s.setId(id * 10);
        s.setFirstName(first);
        s.setLastName("Test");
        s.setGender(Gender.MALE);
        HousingRequest r = new HousingRequest();
        r.setId(id);
        r.setStudent(s);
        r.setStartDate(START);
        r.setEndDate(END);
        return r;
    }

    private Room doubleRoom() {
        RoomType type = new RoomType();
        type.setId(1L);
        type.setName("Double");
        type.setCapacity(2);
        RoomTypePrice price = new RoomTypePrice();
        price.setRoomType(type);
        price.setOccupants(2);
        price.setMonthlyPrice(new BigDecimal("300"));
        price.setDeposit(new BigDecimal("300"));
        type.getPrices().add(price);
        Building b = new Building();
        b.setId(1L);
        b.setName("B1");
        Room room = new Room();
        room.setId(100L);
        room.setBuilding(b);
        room.setFloorNo(1);
        room.setRoomNumber("101A");
        room.setCapacity(2);
        room.setRoomType(type);
        return room;
    }

    @Test
    void studentWithAManualContractIsListedAsUnplaced() {
        HousingRequest can = request(1, "Can");
        HousingRequest emre = request(2, "Emre");
        when(requestRepository.findAllByIdIn(anyCollection())).thenReturn(List.of(can, emre));
        when(roomRepository.findAllWithBuilding()).thenReturn(List.of(doubleRoom()));
        // Emre already has a contract made by hand for these dates
        when(contractRepository.studentHasOverlap(eq(20L), eq(START), eq(END), anyCollection())).thenReturn(true);

        AssignmentService service = new AssignmentService(requestRepository, roomRepository, contractRepository,
                contractService);
        PreviewResponse res = service.preview(new PreviewRequest(List.of(1L, 2L), null, null));

        assertEquals(1, res.placements().size());
        assertEquals(1L, res.placements().get(0).requestId());
        assertEquals(1, res.unplaced().size());
        assertEquals(2L, res.unplaced().get(0).requestId());
        assertTrue(res.unplaced().get(0).reason().contains("Already has a contract"));
    }
}
