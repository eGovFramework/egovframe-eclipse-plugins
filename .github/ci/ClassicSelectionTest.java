import java.nio.file.Path;
import java.util.List;
import java.util.ResourceBundle;
import java.util.zip.ZipFile;

import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.Image;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Label;

import egovframework.dev.imp.ide.wizards.model.NewProjectContext;
import egovframework.dev.imp.ide.wizards.pages.TemplateProjectSelectPage;

public final class ClassicSelectionTest extends TemplateSelectionTest {
    private record Template(String archive, String ddl, int radioKey, int previewKey, int titleKey) {}

    private static final List<Template> TEMPLATES = List.of(
        new Template("egovframe-template-simple.zip", "DATABASE/mysql/all_sht_ddl_mysql.sql", 4, 7, 1),
        new Template("egovframe-template-portal.zip", "DATABASE/mysql/all_pst_ddl_mysql.sql", 5, 8, 4),
        new Template("egovframe-template-enterprise.zip", "DATABASE/mysql/all_ebt_ddl_mysql.sql", 6, 9, 6),
        new Template("egovframe-template-common-components.zip", "script/ddl/mysql/com_DDL_mysql.sql", 11, 12, 7)
    );
    private final ResourceBundle messages = ResourceBundle.getBundle("egovframework.dev.imp.ide.common.messages");
    private final NewProjectContext context = new NewProjectContext();

    @Override
    void run(Display display, Path plugin) throws Exception {
        var page = new TemplateProjectSelectPage("basePage", context) {
            // Resolve the actual icons from the checkout instead of a running OSGi bundle.
            @Override
            public void setImage(Composite parent, GridData data, String path) {
                Label label = new Label(parent, SWT.NONE);
                Image image = new Image(parent.getDisplay(), plugin.resolve(path).toString());
                label.addDisposeListener(event -> image.dispose());
                label.setImage(image);
                label.setLayoutData(data);
            }
        };
        exercise(display, page, TEMPLATES.size(), TEMPLATES.size());
        Path examples = plugin.resolve("examples");
        for (Template template : TEMPLATES) {
            try (var zip = new ZipFile(examples.resolve(template.archive()).toFile())) {
                entry(zip, "pom.xml");
                // All POMs use the same artifactId placeholder; the bundled schemas identify the projects.
                entry(zip, template.ddl());
            }
        }
        System.out.println("Passed Classic mouse, preview, title and ZIP/project checks on Java " + Runtime.version());
    }

    @Override
    void checkTemplate(int index, String label) {
        Template template = TEMPLATES.get(index);
        String key = "wizardspagesTemplateProjectCreationPage";
        expect(label + "radio", messages.getString(key + template.radioKey()), radios.get(index).getText());
        expect(label + "create example", true, context.isCreateExample());
        expect(label + "archive", template.archive(), context.getDefaultExampleFile());
        expect(label + "title", messages.getString("TemplateProjectSelectPage" + template.titleKey()),
            context.getTemplateProjectTitle());
        expect(label + "preview", messages.getString(key + template.previewKey()), previews.get(index).getText());
    }
}
