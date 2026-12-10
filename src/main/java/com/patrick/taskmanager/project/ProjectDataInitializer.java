package com.patrick.taskmanager.project;

import com.patrick.taskmanager.user.User;
import com.patrick.taskmanager.user.UserService;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;

@Component
@Profile("local")
@Order(2)
class ProjectDataInitializer implements CommandLineRunner {

    private final ProjectRepository projectRepository;
    private final UserService userService;

    ProjectDataInitializer(ProjectRepository projectRepository, UserService userService) {
        this.projectRepository = projectRepository;
        this.userService = userService;
    }

    @Override
    public void run(String... args) throws Exception {
        User owner = userService.findUserByUsernameOrThrow("testuser");
        projectRepository.deleteAll();

        Project website = new Project("Website Relaunch", "New company website", owner);
        website.setDeadline(LocalDate.now().plusWeeks(6));
        Project house = new Project("House move", "Everything around moving", owner);
        projectRepository.saveAll(List.of(website, house));
    }
}
