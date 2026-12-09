package com.patrick.taskmanager.task;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

class TaskMapperTest {

    private TaskMapper taskMapper;

    private Task testTask;
    private TaskRequestDTO testRequest;

    @BeforeEach
    void setUp() {
        taskMapper = new TaskMapper();

        testTask = new Task();
        testTask.setId(1L);
        testTask.setTitle("Portfolio Project");
        testTask.setDescription("Testing the portfolio project");
        testTask.setStatus(TaskStatus.OPEN);
        testTask.setPriority(TaskPriority.HIGH);
        testTask.setPlannedAt(LocalDate.of(2026, 3, 20));
        testTask.setDeadline(LocalDate.of(2026, 3, 25));
        testTask.setStartTime(LocalDateTime.of(2026, 3, 20, 9, 0));
        testTask.setEndTime(LocalDateTime.of(2026, 3, 20, 11, 30));
        testTask.setCreatedAt(LocalDateTime.of(2026, 3, 20, 8, 0));

        testRequest = new TaskRequestDTO("Portfolio Project", "Testing the portfolio project", TaskPriority.HIGH, LocalDate.of(2026, 3, 20), LocalDate.of(2026, 3, 25), null);
    }

    // -------------------------
    // toResponseDTO
    // -------------------------

    @Test
    void whenTaskIsValid_thenAllFieldsMappedToResponseDTO() {
        TaskResponseDTO result = taskMapper.toResponseDTO(testTask);

        assertNotNull(result);
        assertEquals(testTask.getId(), result.id());
        assertEquals(testTask.getTitle(), result.title());
        assertEquals(testTask.getDescription(), result.description());
        assertEquals(testTask.getStatus(), result.status());
        assertEquals(testTask.getPriority(), result.priority());
        assertEquals(testTask.getPlannedAt(), result.plannedAt());
        assertEquals(testTask.getDeadline(), result.deadline());
        assertEquals(testTask.getStartTime(), result.startTime());
        assertEquals(testTask.getEndTime(), result.endTime());
        assertEquals(testTask.getCreatedAt(), result.createdAt());
    }

    @Test
    void whenTaskIsNull_thenToResponseDTOReturnsNull() {
        assertNull(taskMapper.toResponseDTO(null));
    }

    // -------------------------
    // toEntity
    // -------------------------

    @Test
    void whenRequestDTOIsValid_thenAllFieldsMappedToEntity() {
        Task result = taskMapper.toEntity(testRequest);

        assertNotNull(result);
        assertEquals(testRequest.title(), result.getTitle());
        assertEquals(testRequest.description(), result.getDescription());
        assertEquals(testRequest.priority(), result.getPriority());
        assertEquals(testRequest.plannedAt(), result.getPlannedAt());
        assertEquals(testRequest.deadline(), result.getDeadline());
    }

    @Test
    void whenRequestDTOIsNull_thenToEntityReturnsNull() {
        assertNull(taskMapper.toEntity(null));
    }

    @Test
    void whenRequestDTOIsMapped_thenIdAndTimestampsAreNotSet() {
        Task result = taskMapper.toEntity(testRequest);

        assertNull(result.getId());
        assertNull(result.getStartTime());
        assertNull(result.getEndTime());
        assertNull(result.getCreatedAt());
    }
}