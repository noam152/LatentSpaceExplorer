package history;

import gui.LatentSpaceView;

/**
 * Command to handle selecting a word, allowing the user to undo and go back
 * to the previously selected word.
 */
public class SelectWordCommand implements ICommand {

    private LatentSpaceView view;    // The receiver: the UI component to update
    private String previousWord;     // The state BEFORE the execution
    private String newWord;          // The state AFTER the execution

    public SelectWordCommand(LatentSpaceView view, String previousWord, String newWord) {
        this.view = view;
        this.previousWord = previousWord;
        this.newWord = newWord;
    }

    @Override
    public void execute() {
        // Trigger the selection of the new word
        selectWord(newWord);
    }

    @Override
    public void undo() {
        // Revert to the previously selected word
        selectWord(previousWord);
    }

    /**
     * Helper method to handle the actual selection logic securely.
     */
    private void selectWord(String word) {
        if (word == null || word.trim().isEmpty()) {
            // Clear the selection if the previous state was "nothing selected"
            view.searchAndSelectWord("");
        } else {
            view.searchAndSelectWord(word);
        }
    }
}