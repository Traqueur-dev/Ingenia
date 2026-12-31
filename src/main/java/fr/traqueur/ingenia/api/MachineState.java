package fr.traqueur.ingenia.api;

/** What a machine is doing. Only a running machine costs something to the server. */
public enum MachineState {
    /** Nothing to do. */
    IDLE,
    /** At least one input is being processed. */
    RUNNING,
    /** The work waits for fuel, its progress is kept. */
    NO_FUEL,
    /** The results do not fit in the outputs, they wait inside the machine. */
    FULL,
    /** The structure is not complete, the progress is kept. */
    INCOMPLETE,
    /** The {@link Processor} failed. The machine keeps its content and tries again when an item moves. */
    ERROR
}
