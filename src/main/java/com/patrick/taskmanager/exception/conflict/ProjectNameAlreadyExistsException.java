package com.patrick.taskmanager.exception.conflict;

public class ProjectNameAlreadyExistsException extends ConflictException {
    public ProjectNameAlreadyExistsException(String name) {
        super("A project with the name '" + name + "' already exists");
    }
}
