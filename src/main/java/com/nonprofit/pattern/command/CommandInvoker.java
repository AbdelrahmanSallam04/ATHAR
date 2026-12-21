package com.nonprofit.pattern.command;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Stack;

/**
 * Invoker of the Command pattern.
 * Executes manager commands and maintains a LIFO history stack supporting undo.
 * Aligns with the Commands namespace in the UML class diagram.
 */
public class CommandInvoker {

    private final Stack<IManagerCommand> history = new Stack<>();

    /** Executes the command and pushes it onto the history stack. */
    public void executeCommand(IManagerCommand command) {
        if (command == null) {
            throw new IllegalArgumentException("Command cannot be null.");
        }
        command.execute();
        history.push(command);
    }

    /** Undoes the most recently executed command, if any. */
    public void undoLast() {
        if (!history.isEmpty()) {
            IManagerCommand last = history.pop();
            last.undo();
        }
    }

    /** Returns an unmodifiable snapshot of the command history. */
    public List<IManagerCommand> getHistory() {
        return Collections.unmodifiableList(new ArrayList<>(history));
    }
}
