package io.github.gchaldu.cli;

import picocli.CommandLine;
import picocli.CommandLine.Command;
import picocli.CommandLine.ExitCode;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Option;
import picocli.CommandLine.Spec;

import java.util.concurrent.Callable;

@Command(
        name = "gchaldu",
        synopsisHeading = "Uso: ",
        optionListHeading = "Opciones:%n",
        versionProvider = GchalduVersionProvider.class
)
public class GchalduCommand implements Callable<Integer> {

    @Spec
    CommandSpec spec;

    @Option(names = {"-h", "--help"}, usageHelp = true, description = "Muestra este mensaje de ayuda y sale.")
    boolean helpRequested;

    @Option(names = {"-V", "--version"}, versionHelp = true, description = "Muestra la información de versión y sale.")
    boolean versionRequested;

    @Override
    public Integer call() {
        spec.commandLine().usage(spec.commandLine().getOut());
        return ExitCode.OK;
    }

    public static CommandLine newCommandLine() {
        return new CommandLine(new GchalduCommand())
                .setParameterExceptionHandler(new GchalduParameterExceptionHandler());
    }
}
