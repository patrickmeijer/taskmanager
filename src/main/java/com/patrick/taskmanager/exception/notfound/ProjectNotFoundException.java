package com.patrick.taskmanager.exception.notfound;

public class ProjectNotFoundException extends ResourceNotFoundException {
    public ProjectNotFoundException(Long id) {
        super("Project with id " + id + " not found");
    }
}
