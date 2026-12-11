package es.ull.simulation.hta.osdi;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Paths;

import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.semanticweb.owlapi.io.OWLOntologyDocumentSource;
import org.slf4j.Logger;

import com.beust.jcommander.JCommander;

import es.ull.simulation.hta.config.JsonOutputConfigProvider;
import es.ull.simulation.hta.osdi.cliargs.CheckOsdiArgs;
import es.ull.simulation.hta.osdi.cliargs.GenerateExcelOsdiArgs;
import es.ull.simulation.hta.osdi.cliargs.RootArgs;
import es.ull.simulation.hta.osdi.cliargs.RunDESOsdiArgs;
import es.ull.simulation.hta.osdi.decisiontree.Model;
import es.ull.simulation.hta.osdi.decisiontree.SingleDiseaseAndPopulationModel;
import es.ull.simulation.hta.osdi.decisiontree.excelport.HTAExcelModelFactory;
import es.ull.simulation.hta.osdi.decisiontree.factories.CentralModelFactory;
import es.ull.simulation.hta.osdi.decisiontree.verification.ExtremeValueVerifier;
import es.ull.simulation.hta.osdi.decisiontree.verification.VerificationReport;
import es.ull.simulation.hta.osdi.des.OSDiExperiment;
import es.ull.simulation.hta.osdi.ontology.ExperimentWrapper;
import es.ull.simulation.hta.osdi.ontology.OSDiWrapper;
import es.ull.simulation.ontology.OntologyLoader;

public class OSDiMain {
	private static final Logger log = org.slf4j.LoggerFactory.getLogger(OSDiMain.class);

    private static void runCheck(CheckOsdiArgs args) {
        try {
            OWLOntologyDocumentSource source = OntologyLoader.getOntologyDocumentSourceFromString(args.osdiPath);
            OSDiWrapper osdi = new OSDiWrapper.Builder().build(source);
            // Just try to get the experiment
            osdi.buildExperiment(osdi.toIRI(args.osdiExperiment));
        } catch (Exception e) {
            log.error("Error checking OSDi experiment " + args.osdiExperiment + " at " + args.osdiPath, e);
        }
    }

    /**
     * Generates the Excel file of a decision tree and, if asked, verifies it with extreme values (see {@link ExtremeValueVerifier})
     * @param args The arguments of the command
     * @return false if the verification found a scenario that fails; true otherwise
     */
    private static boolean runGenerateExcel(GenerateExcelOsdiArgs args) {
        try {
            OWLOntologyDocumentSource source = OntologyLoader.getOntologyDocumentSourceFromString(args.osdiPath);
            OSDiWrapper osdi = new OSDiWrapper.Builder().build(source);
            ExperimentWrapper experiment = osdi.buildExperiment(osdi.toIRI(args.osdiExperiment));
            CentralModelFactory.registerDefaultFactories();
            Model tempModel = CentralModelFactory.create(experiment);
            if (!(tempModel instanceof SingleDiseaseAndPopulationModel singleModel)) {
                log.error("The OSDi experiment " + args.osdiExperiment + " at " + args.osdiPath + " does not represent a single disease and population decision tree model. Currently, only this type of model is supported for Excel generation.");
            }
            else {
                HTAExcelModelFactory.build(args.excelPath, singleModel);
                if (args.verify) {
                    // The file that was written is verified, not the model in memory
                    try (InputStream in = Files.newInputStream(Paths.get(args.excelPath)); Workbook workbook = new XSSFWorkbook(in)) {
                        final VerificationReport report = new ExtremeValueVerifier(singleModel).verify(workbook);
                        System.out.println(report);
                        return !report.hasFailures();
                    }
                }
            }
        } catch (Exception e) {
            log.error("Error generating simulation model from OSDi experiment " + args.osdiExperiment + " at " + args.osdiPath, e);
        }
        return true;
    }

    private static void runDES(RunDESOsdiArgs args) {
        if (args.htaArguments.outputsConfigFile == null) {
            log.error("runDES needs a configuration file for the outputs (--outputs): the simulation would produce no results without it");
            return;
        }
        try {
            OWLOntologyDocumentSource source = OntologyLoader.getOntologyDocumentSourceFromString(args.osdiPath);
            OSDiWrapper osdi = new OSDiWrapper.Builder().build(source);

            OSDiExperimentConfigurationProvider configProvider = new OSDiExperimentConfigurationProvider(args, osdi);
            JsonOutputConfigProvider outputConfigProvider = new JsonOutputConfigProvider(args.htaArguments.outputsConfigFile);
            OSDiExperiment desExperiment = new OSDiExperiment(configProvider, outputConfigProvider);
            desExperiment.initializeModel();
            desExperiment.run();
        } catch (Exception e) {
            log.error("Error running DES simulation from OSDi experiment " + args.osdiExperiment + " at " + args.osdiPath, e);
        }
    }
    /**
     * Ends the program with exit code 2 when a command fails, e.g., when a scenario of the extreme value verification fails
     * @param succeeded Whether the command succeeded
     */
    private static void exitOnFailure(boolean succeeded) {
        if (!succeeded) {
            System.exit(2);
        }
    }

    public static void main(String[] args) {
        RootArgs root = new RootArgs();
        CheckOsdiArgs check = new CheckOsdiArgs();
        GenerateExcelOsdiArgs genExcel = new GenerateExcelOsdiArgs();
        RunDESOsdiArgs runDES = new RunDESOsdiArgs();
        
        JCommander jc = JCommander.newBuilder()
            .addObject(root)
            .addCommand("check", check)
            .addCommand("genExcel", genExcel)
            .addCommand("runDES", runDES)
            .build();

        jc.parse(args);

        if (root.help || jc.getParsedCommand() == null) {
            jc.usage();
            return;
        }

        switch (jc.getParsedCommand()) {
            case "check" -> runCheck(check);
            case "genExcel" -> exitOnFailure(runGenerateExcel(genExcel));
            case "runDES" -> runDES(runDES);
            default -> throw new IllegalStateException("Unknown command");
        }
    }
}
