package com.patrick.taskmanager.project;

import com.patrick.taskmanager.user.User;
import org.springframework.stereotype.Component;

@Component
public class ProjectTestSupport {

    private final ProjectRepository projectRepository;

    ProjectTestSupport(ProjectRepository projectRepository) {
        this.projectRepository = projectRepository;
    }

    public Project createProject(String name, String description, User user) {
        Project project = new Project(name, description, user);
        return projectRepository.save(project);
    }

    public Project createProject(String name, User user) {
        return createProject(name, "Default description", user);
    }
}
