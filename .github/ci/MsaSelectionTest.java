import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.ResourceBundle;
import java.util.zip.ZipFile;

import org.eclipse.swt.widgets.Display;

import egovframework.boot.dev.imp.ide.wizards.model.NewProjectContext;
import egovframework.boot.dev.imp.ide.wizards.pages.TemplateMSAProjectSelectPage;

public final class MsaSelectionTest extends TemplateSelectionTest {
    private record Template(String key, String project) {}

    private static final List<Template> TEMPLATES = List.of(
        new Template("Discovery", "msa-discovery"),
        new Template("Config", "msa-config"),
        new Template("Gateway", "msa-apigateway"),
        new Template("Board", "msa-board-service"),
        new Template("Portal", "msa-portal-service"),
        new Template("User", "msa-user-service"),
        new Template("ReserveCheck", "msa-reserve-check-service"),
        new Template("ReserveItem", "msa-reserve-item-service"),
        new Template("ReserveRequest", "msa-reserve-request-service")
    );
    private final ResourceBundle messages = ResourceBundle.getBundle("egovframework.boot.dev.imp.ide.common.messages");
    private final NewProjectContext context = new NewProjectContext();

    @Override
    void run(Display display, Path plugin) throws Exception {
        exercise(display, new TemplateMSAProjectSelectPage("basePage", context), TEMPLATES.size(), 1);
        Path examples = plugin.resolve("examples");
        for (Template template : TEMPLATES) {
            try (var zip = new ZipFile(examples.resolve(template.project() + ".zip").toFile())) {
                var settings = entry(zip, "settings.gradle");
                String script = new String(zip.getInputStream(settings).readAllBytes(), StandardCharsets.UTF_8);
                String root = "rootProject.name = '" + template.project() + "'";
                if (!script.contains(root)) throw new AssertionError(zip.getName() + ": expected " + root);
            }
        }
        System.out.println("Passed MSA mouse, preview, title and ZIP/project checks on Java " + Runtime.version());
    }

    @Override
    void checkTemplate(int index, String label) {
        Template template = TEMPLATES.get(index);
        String key = "wizardspagesBootTemplateMSAProjectCreationPage" + template.key();
        expect(label + "radio", messages.getString(key + "Title"), radios.get(index).getText());
        expect(label + "create example", true, context.isCreateExample());
        expect(label + "archive", template.project() + ".zip", context.getDefaultExampleFile());
        expect(label + "title", messages.getString("bootTemplateMSAProjectSelectPage" + template.key()),
            context.getTemplateProjectTitle());
        expect(label + "preview", messages.getString(key + "Desc"), previews.get(0).getText());
    }
}
