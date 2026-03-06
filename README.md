# aico-jetbrains-plugin

A JetBrains IDE plugin for the [aico](https://github.com/jurriaan/aico) command-line tool. It acts as a powerful visual frontend that embraces the `aico` philosophy of explicit context control, human-in-the-loop execution, and manual diff review.

## Features

* **Context Management**: Right-click files in the Project View or Editor to instantly `aico add` or `aico drop` them from the LLM's memory.
* **Aico Dashboard**: A dedicated Tool Window featuring a live, hierarchical tree-view of your active AI context, active session model, and real-time token usage.
* **Integrated Terminal**: A side-by-side (or top-and-bottom) terminal configuration to seamlessly run `aico ask` and `aico gen` without leaving the tool window.
* **Native Patch Review**: A "Review Last Patch" button that pipes `aico last` directly into JetBrains' powerful native visual diff viewer, letting you selectively review, tweak, and apply AI-generated code modifications.

## Installation

1. Build the plugin artifact by running `./gradlew buildPlugin` in your terminal.
2. The compiled `.zip` file will be generated in `build/distributions/`.
3. Open your JetBrains IDE, navigate to **Settings > Plugins**, click the **⚙️ Gear icon**, and select **Install Plugin from Disk...**.
4. Select the `.zip` file and restart your IDE.

------

**NOTE**: this README and the plugin was shamelessly written by aico and reviewed by me. :)