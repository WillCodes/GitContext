# GitContext

An IntelliJ plugin that sends files from the Commit tool window to a [JetBrains Air](https://www.jetbrains.com/help/air-ides/air-overview.html) agent session, for example to have an agent review your changes before you commit.

## Features

- **Toolbar button** above the commit message: asks the agent to review the files selected for commit, including unversioned ones. If none are selected, it selects them all first. It replaces whatever is in the message box, including attachments, with a review request and one attachment that lists the files.
- **Context menu entry** in the changes list: adds selections that include unversioned files. For other files, use Air's own **Add to Agent Context**.

Files go to the open agent session. If several are open, you choose one; if none are, a new session prompt opens. Nothing is sent until you submit the prompt.

The agent receives file paths and change types rather than diffs. If only some lines of a file are selected, it is still pointed at the whole file.

The button uses internal Air classes, so an IDE update may require a plugin update.

## Requirements

- IntelliJ IDEA 2026.3 or later, with the bundled Air plugin enabled
- JDK 25 to build

## Development

```shell
./gradlew runIde        # start a test IDE with the plugin
./gradlew buildPlugin   # create the plugin ZIP in build/distributions
./gradlew verifyPlugin  # check compatibility
```

## Installation

Build the ZIP, then in the IDE choose **Settings | Plugins | ⚙ | Install Plugin from Disk…**
