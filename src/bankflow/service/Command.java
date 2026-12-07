package bankflow.service;

/** An action that can be undone (Command pattern). */
public interface Command {
    String description();
    void execute();
    void undo();
}
