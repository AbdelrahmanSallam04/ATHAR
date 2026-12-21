set windows-shell := ["powershell.exe", "-NoLogo", "-Command"]

# Run the ATHAR app right away (default)
default: run

# Launch the JavaFX application
run:
    mvn javafx:run

# Compile the project
build:
    mvn compile

# Clean build artifacts
clean:
    mvn clean
