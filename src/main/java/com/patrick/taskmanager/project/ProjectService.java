package com.patrick.taskmanager.project;

import com.patrick.taskmanager.exception.conflict.ProjectNameAlreadyExistsException;
import com.patrick.taskmanager.exception.notfound.ProjectNotFoundException;
import com.patrick.taskmanager.user.User;
import com.patrick.taskmanager.user.UserRole;
import com.patrick.taskmanager.user.UserService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;

@Service
@Transactional(readOnly = true)
public class ProjectService {

    private final ProjectRepository projectRepository;
    private final ProjectMapper projectMapper;
    private final UserService userService;

    ProjectService(ProjectRepository projectRepository, ProjectMapper projectMapper, UserService userService) {
        this.projectRepository = projectRepository;
        this.projectMapper = projectMapper;
        this.userService = userService;
    }

    public Project findProjectByIdOrThrow(Long id) {
        Project project = projectRepository.findById(id)
                .orElseThrow(() -> new ProjectNotFoundException(id));
        if (!isAdmin() && !project.getUser().getUsername().equals(currentUsername())) {
            throw new AccessDeniedException("You do not have permission to access this project");
        }
        return project;
    }

    Page<ProjectResponseDTO> getMyProjects(Pageable pageable) {
        return projectRepository.findByUserUsername(currentUsername(), pageable)
                .map(projectMapper::toResponseDTO);
    }

    ProjectResponseDTO getProjectById(Long id) {
        return projectMapper.toResponseDTO(findProjectByIdOrThrow(id));
    }

    @Transactional
    ProjectResponseDTO create(ProjectRequestDTO request) {
        User owner = userService.findUserByUsernameOrThrow(currentUsername());
        assertNameAvialable(owner.getId(), request.name(), null);
        return projectMapper.toResponseDTO(projectRepository.save(projectMapper.toEntity(request, owner)));
    }

    @Transactional
    ProjectResponseDTO update(Long id, ProjectRequestDTO request) {
        Project project = findProjectByIdOrThrow(id);
        assertNameAvialable(project.getUser().getId(), request.name(), id);
        projectMapper.updateEntity(project, request);
        return projectMapper.toResponseDTO(projectRepository.saveAndFlush(project));
    }

    @Transactional
    ProjectResponseDTO setArchived(Long id, boolean archived) {
        Project project = findProjectByIdOrThrow(id);
        project.setArchived(archived);
        return projectMapper.toResponseDTO(projectRepository.saveAndFlush(project));
    }

    @Transactional
    void delete(Long id) {
        projectRepository.delete(findProjectByIdOrThrow(id));
    }

    private void assertNameAvialable(Long userId, String name, Long currentId) {
        boolean taken = currentId == null
                ? projectRepository.existsByUserIdAndName(userId, name)
                : projectRepository.existsByUserIdAndNameAndIdNot(userId, name, currentId);
        if (taken) {
            throw new ProjectNameAlreadyExistsException(name);
        }
    }

    private static String currentUsername() {
        return SecurityContextHolder.getContext().getAuthentication().getName();
    }

    private static boolean isAdmin() {
        return Objects.requireNonNull(SecurityContextHolder.getContext().getAuthentication())
                .getAuthorities().stream()
                .anyMatch(a -> Objects.equals(a.getAuthority(), UserRole.ROLE_ADMIN.name()));
    }
}
