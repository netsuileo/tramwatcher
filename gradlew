#!/bin/sh

if [ -n "$JAVA_HOME" ]; then
    java_command="$JAVA_HOME/bin/java"
else
    java_command=java
fi

script_dir=$(dirname "$0")
exec "$java_command" -jar "$script_dir/gradle/wrapper/gradle-wrapper.jar" "$@"
