package com.patrick.taskmanager.task;

import com.patrick.taskmanager.exception.InvalidTaskException;
import com.patrick.taskmanager.exception.notfound.TaskNotFoundException;
import com.patrick.taskmanager.user.User;
import com.patrick.taskmanager.user.UserService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.*;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TaskServiceTest {

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private TaskMapper taskMapper;

    @Mock
    private UserService userService;

    @InjectMocks
    private TaskService taskService;

    private Task testTask;
    private TaskRequestDTO testRequest;
    private TaskResponseDTO testResponse;

    @BeforeEach
    void setUp() {
        SecurityContext securityContext = mock(SecurityContext.class);
        Authentication authentication = mock(Authentication.class);
        when(authentication.getName()).thenReturn("testuser");
        when(securityContext.getAuthentication()).thenReturn(authentication);
        SecurityContextHolder.setContext(securityContext);

        User testUser = new User();
        testUser.setUsername("testuser");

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

        testTask.setUser(testUser);

        testRequest = new TaskRequestDTO("Portfolio Project", "Testing the portfolio project", TaskPriority.HIGH, LocalDate.of(2026, 3, 20), LocalDate.of(2026, 3, 25), null);

        testResponse = new TaskResponseDTO(1L, "Portfolio Project", "Testing the portfolio project", TaskStatus.OPEN, TaskPriority.HIGH, LocalDate.of(2026, 3, 20), LocalDate.of(2026, 3, 25), LocalDateTime.of(2026, 3, 20, 9, 0), LocalDateTime.of(2026, 3, 20, 11, 30), null, null, null);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    // -------------------------
    // searchTasks
    // -------------------------

    @Test
    void whenAllFiltersProvided_thenReturnFilteredTasks() {
        Pageable pageable = PageRequest.of(0, 10, Sort.by("createdAt").descending());
        Page<Task> taskPage = new PageImpl<>(List.of(testTask));

        when(taskRepository.findAllByFilters("testuser", TaskStatus.OPEN, TaskPriority.HIGH, "Portfolio Project", pageable))
                .thenReturn(taskPage);
        when(taskMapper.toResponseDTO(testTask)).thenReturn(testResponse);

        Page<TaskResponseDTO> result = taskService.searchTasks(TaskStatus.OPEN, TaskPriority.HIGH, "Portfolio Project", pageable);

        assertEquals(1, result.getTotalElements());
        assertEquals("Portfolio Project", result.getContent().get(0).title());
        verify(taskRepository, times(1)).findAllByFilters("testuser", TaskStatus.OPEN, TaskPriority.HIGH, "Portfolio Project", pageable);
        verify(taskMapper, times(1)).toResponseDTO(testTask);
    }

    @Test
    void whenNoFilters_thenReturnAllTasksSorted() {
        Pageable pageable = PageRequest.of(0, 10, Sort.by("createdAt").descending());
        Page<Task> taskPage = new PageImpl<>(List.of(testTask));

        when(taskRepository.findAllByFilters("testuser", null, null, null, pageable)).thenReturn(taskPage);
        when(taskMapper.toResponseDTO(testTask)).thenReturn(testResponse);

        Page<TaskResponseDTO> result = taskService.searchTasks(null, null, null, pageable);

        assertEquals(1, result.getTotalElements());
        verify(taskRepository, times(1)).findAllByFilters("testuser", null, null, null, pageable);
    }

    @Test
    void whenStatusProvided_thenReturnTasksByStatus() {
        Pageable pageable = PageRequest.of(0, 10);
        Page<Task> taskPage = new PageImpl<>(List.of(testTask));

        when(taskRepository.findAllByFilters("testuser", TaskStatus.OPEN, null, null, pageable)).thenReturn(taskPage);
        when(taskMapper.toResponseDTO(testTask)).thenReturn(testResponse);

        Page<TaskResponseDTO> result = taskService.searchTasks(TaskStatus.OPEN, null, null, pageable);

        assertEquals(1, result.getTotalElements());
        verify(taskRepository, times(1)).findAllByFilters("testuser", TaskStatus.OPEN, null, null, pageable);
    }

    @Test
    void whenPriorityProvided_thenReturnTasksByPriority() {
        Pageable pageable = PageRequest.of(0, 10);
        Page<Task> taskPage = new PageImpl<>(List.of(testTask));

        when(taskRepository.findAllByFilters("testuser", null, TaskPriority.HIGH, null, pageable)).thenReturn(taskPage);
        when(taskMapper.toResponseDTO(testTask)).thenReturn(testResponse);

        Page<TaskResponseDTO> result = taskService.searchTasks(null, TaskPriority.HIGH, null, pageable);

        assertEquals(1, result.getTotalElements());
        verify(taskRepository, times(1)).findAllByFilters("testuser", null, TaskPriority.HIGH, null, pageable);
    }

    @Test
    void whenPriorityAndStatusProvided_thenReturnTasksByBoth() {
        Pageable pageable = PageRequest.of(0, 10);
        Page<Task> taskPage = new PageImpl<>(List.of(testTask));

        when(taskRepository.findAllByFilters("testuser", TaskStatus.OPEN, TaskPriority.HIGH, null, pageable)).thenReturn(taskPage);
        when(taskMapper.toResponseDTO(testTask)).thenReturn(testResponse);

        Page<TaskResponseDTO> result = taskService.searchTasks(TaskStatus.OPEN, TaskPriority.HIGH, null, pageable);

        assertEquals(1, result.getTotalElements());
        verify(taskRepository, times(1)).findAllByFilters("testuser", TaskStatus.OPEN, TaskPriority.HIGH, null, pageable);
    }

    @Test
    void whenTitleProvided_thenReturnTasksByTitle() {
        Pageable pageable = PageRequest.of(0, 10);
        Page<Task> taskPage = new PageImpl<>(List.of(testTask));

        when(taskRepository.findAllByFilters("testuser", null, null, "Portfolio Project", pageable)).thenReturn(taskPage);
        when(taskMapper.toResponseDTO(testTask)).thenReturn(testResponse);

        Page<TaskResponseDTO> result = taskService.searchTasks(null, null, "Portfolio Project", pageable);

        assertEquals(1, result.getTotalElements());
        verify(taskRepository, times(1)).findAllByFilters("testuser", null, null, "Portfolio Project", pageable);
    }

    // -------------------------
    // getAllTasksForAdmin
    // -------------------------

    @Test
    void whenGetTasksForAdmin_thenReturnAllTasks() {
        Pageable pageable = PageRequest.of(0, 10, Sort.by("title").ascending());
        Page<Task> taskPage = new PageImpl<>(List.of(testTask));

        when(taskRepository.findAll(pageable)).thenReturn(taskPage);
        when(taskMapper.toResponseDTO(testTask)).thenReturn(testResponse);

        Page<TaskResponseDTO> result = taskService.getAllTasksForAdmin(pageable);

        assertNotNull(result);
        assertEquals(1, result.getTotalElements());
        verify(taskRepository, times(1)).findAll(pageable);
        verify(taskRepository, never()).findAllByFilters(any(), any(), any(), any(), any());
        verify(taskMapper, times(1)).toResponseDTO(testTask);
    }

    // -------------------------
    // getTaskById
    // -------------------------

    @Test
    void whenGetTaskById_andTaskExists_thenReturnResponseDTO() {
        Long taskId = 1L;
        when(taskRepository.findById(taskId)).thenReturn(Optional.of(testTask));
        when(taskMapper.toResponseDTO(testTask)).thenReturn(testResponse);

        TaskResponseDTO result = taskService.getTaskById(taskId);

        assertNotNull(result);
        assertEquals("Portfolio Project", result.title());
        verify(taskRepository, times(1)).findById(taskId);
        verify(taskMapper, times(1)).toResponseDTO(testTask);
    }

    @Test
    void whenGetTaskById_andTaskDoesNotExist_thenThrowNotFoundException() {
        Long taskId = 999L;
        when(taskRepository.findById(taskId)).thenReturn(Optional.empty());

        assertThrows(TaskNotFoundException.class, () -> taskService.getTaskById(taskId));
        verify(taskMapper, never()).toResponseDTO(any());
    }

    // -------------------------
    // save
    // -------------------------

    @Test
    void whenTaskIsValid_thenTaskIsSaved() {
        when(taskMapper.toEntity(testRequest)).thenReturn(testTask);
        when(taskRepository.save(testTask)).thenReturn(testTask);
        when(taskMapper.toResponseDTO(testTask)).thenReturn(testResponse);

        TaskResponseDTO result = taskService.save(testRequest);

        assertNotNull(result);
        assertEquals("Portfolio Project", result.title());
        verify(taskRepository, times(1)).save(testTask);
        verify(taskMapper, times(1)).toResponseDTO(testTask);
    }

    @Test
    void whenTaskHasNoStatus_thenStatusDefaultsToOpen() {
        testTask.setStatus(null);
        when(taskMapper.toEntity(testRequest)).thenReturn(testTask);
        when(taskRepository.save(testTask)).thenReturn(testTask);
        when(taskMapper.toResponseDTO(testTask)).thenReturn(testResponse);

        taskService.save(testRequest);

        assertEquals(TaskStatus.OPEN, testTask.getStatus());
    }

    @Test
    void whenDeadlineIsBeforePlannedAt_thenThrowException() {
        testTask.setDeadline(testTask.getPlannedAt().minusDays(1));
        when(taskMapper.toEntity(testRequest)).thenReturn(testTask);

        assertThrows(InvalidTaskException.class, () -> taskService.save(testRequest));
        verify(taskRepository, never()).save(any(Task.class));
    }

    @Test
    void whenEndTimeIsBeforeStartTime_thenThrowException() {
        testTask.setEndTime(testTask.getStartTime().minusHours(1));
        when(taskMapper.toEntity(testRequest)).thenReturn(testTask);

        assertThrows(InvalidTaskException.class, () -> taskService.save(testRequest));
        verify(taskRepository, never()).save(any(Task.class));
    }

    // -------------------------
    // update
    // -------------------------

    @Test
    void whenIdExistsAndDataIsValid_thenTaskIsUpdated() {
        Long taskId = 1L;
        TaskRequestDTO updateRequest = new TaskRequestDTO("Updated Title", "Updated Description", TaskPriority.HIGH, LocalDate.of(2026, 3, 20), LocalDate.of(2026, 3, 25), null);

        when(taskRepository.findById(taskId)).thenReturn(Optional.of(testTask));
        when(taskRepository.save(testTask)).thenReturn(testTask);
        when(taskMapper.toResponseDTO(testTask)).thenReturn(testResponse);

        TaskResponseDTO result = taskService.update(taskId, updateRequest);

        assertNotNull(result);
        verify(taskRepository, times(1)).findById(taskId);
        verify(taskRepository, times(1)).save(testTask);
        verify(taskMapper, times(1)).toResponseDTO(testTask);
    }

    @Test
    void whenUpdateTask_andIdDoesNotExist_thenThrowNotFoundException() {
        Long nonExistingId = 999L;
        when(taskRepository.findById(nonExistingId)).thenReturn(Optional.empty());

        assertThrows(TaskNotFoundException.class, () -> taskService.update(nonExistingId, testRequest));
        verify(taskRepository, never()).save(any(Task.class));
    }

    // -------------------------
    // deleteTaskById
    // -------------------------

    @Test
    void whenDeleteTaskById_andTaskExists_thenTaskIsDeleted() {
        Long taskId = 1L;
        when(taskRepository.findById(taskId)).thenReturn(Optional.of(testTask));

        taskService.deleteTaskById(taskId);

        verify(taskRepository, times(1)).delete(testTask);
    }

    @Test
    void whenDeleteTaskById_andTaskDoesNotExist_thenThrowNotFoundException() {
        Long taskId = 999L;
        when(taskRepository.findById(taskId)).thenReturn(Optional.empty());

        assertThrows(TaskNotFoundException.class, () -> taskService.deleteTaskById(taskId));
        verify(taskRepository, never()).delete(any());
    }
}