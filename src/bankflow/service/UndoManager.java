package bankflow.service;

import java.util.ArrayDeque;
import java.util.Deque;

/** Undo / redo history of {@link Command}s. Keeps the last {@value #LIMIT} actions. */
public final class UndoManager {
    private static final int LIMIT = 50;
    private final Deque<Command> undoStack = new ArrayDeque<>();
    private final Deque<Command> redoStack = new ArrayDeque<>();

    /** Runs the command and remembers it. If it throws, nothing is remembered. */
    public synchronized void run(Command c) {
        c.execute();
        undoStack.push(c);
        if (undoStack.size() > LIMIT) undoStack.removeLast();
        redoStack.clear();
    }

    public synchronized boolean canUndo() { return !undoStack.isEmpty(); }
    public synchronized boolean canRedo() { return !redoStack.isEmpty(); }
    public synchronized String undoText() { return undoStack.isEmpty() ? null : undoStack.peek().description(); }
    public synchronized String redoText() { return redoStack.isEmpty() ? null : redoStack.peek().description(); }

    /** Undoes the last action and returns its description (null if there was nothing to undo). */
    public synchronized String undo() {
        if (undoStack.isEmpty()) return null;
        Command c = undoStack.pop();
        c.undo();
        redoStack.push(c);
        return c.description();
    }

    public synchronized String redo() {
        if (redoStack.isEmpty()) return null;
        Command c = redoStack.pop();
        c.execute();
        undoStack.push(c);
        return c.description();
    }

    public synchronized void clear() { undoStack.clear(); redoStack.clear(); }
}
