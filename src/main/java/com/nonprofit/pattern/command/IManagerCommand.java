package com.nonprofit.pattern.command;

/**
 * Command interface of the Command pattern for reversible manager actions.
 * Aligns with the Commands namespace in the UML class diagram.
 */
public interface IManagerCommand {
    void execute();

    void undo();

    String getDescription();
}
