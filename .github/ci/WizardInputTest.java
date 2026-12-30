package local;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.zip.ZipFile;

import org.eclipse.core.resources.ResourcesPlugin;
import org.eclipse.core.runtime.FileLocator;
import org.eclipse.core.runtime.Platform;
import org.eclipse.jface.dialogs.IDialogConstants;
import org.eclipse.jface.viewers.StructuredSelection;
import org.eclipse.jface.wizard.WizardDialog;
import org.eclipse.swt.SWT;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Text;
import org.eclipse.ui.IStartup;
import org.eclipse.ui.PlatformUI;

/** Runs only inside a disposable JEE workbench. Exercise the registered wizards, not copies of their listeners. */
public class WizardInputTest implements IStartup {
    private static final String CLASSIC = "dev.imp.ide.wizards.egovtemplateprojectwizard";
    private static final String MSA = "boot.dev.imp.ide.wizards.egovmsatemplateprojectwizard";

    @Override
    public void earlyStartup() {
        PlatformUI.getWorkbench().getDisplay().asyncExec(() -> {
            try {
                System.out.println("WIZARD " + Platform.getProduct().getId() + " " + Runtime.version());
                for (String id : List.of("dev.imp.ide.wizards.egovwebprojectwizard",
                        "boot.dev.imp.ide.wizards.egovbootwebprojectwizard",
                        "boot.dev.imp.ide.wizards.egovboottemplateprojectwizard",
                        "mdev.imp.ide.wizards.egovmobliewebprojectwizard",
                        "mdev.imp.ide.wizards.egovmobiletemplateprojectwizard",
                        "bdev.imp.ide.wizards.egovbatchtemplateprojectwizard",
                        "hdev.imp.ide.wizards.newdeviceapi", MSA, CLASSIC)) {
                    exercise(id);
                }
                System.out.println("WIZARD PASS");
            } catch (Throwable failure) {
                failure.printStackTrace();
            } finally {
                PlatformUI.getWorkbench().close();
            }
        });
    }

    private static class Dialog extends WizardDialog {
        Dialog(String id) throws Exception {
            super(PlatformUI.getWorkbench().getActiveWorkbenchWindow().getShell(),
                    PlatformUI.getWorkbench().getNewWizardRegistry().findWizard("egovframework." + id).createWizard());
            ((org.eclipse.ui.IWorkbenchWizard) getWizard()).init(PlatformUI.getWorkbench(), StructuredSelection.EMPTY);
            setBlockOnOpen(false);
            open();
            getShell().forceActive();
        }

        // These controls are protected and declared at different levels in the five plug-ins.
        Object field(String name) throws ReflectiveOperationException {
            var page = getCurrentPage();
            for (Class<?> c = page.getClass(); c != null; c = c.getSuperclass()) {
                for (var field : c.getDeclaredFields()) {
                    if (field.getName().equals(name)) {
                        field.setAccessible(true);
                        return field.get(page);
                    }
                }
            }
            throw new NoSuchFieldException(page.getName() + ": " + name);
        }

        void checkFinish(boolean expected) {
            if (getButton(IDialogConstants.FINISH_ID).isEnabled() != expected) {
                throw new AssertionError(getCurrentPage().getName() + " Finish expected " + expected
                        + ": " + getCurrentPage().getErrorMessage());
            }
        }

        void advanceToInputs() {
            for (int i = 1; i < getWizard().getPageCount(); i++) navigate(IDialogConstants.NEXT_ID);
        }

        void navigate(int id) {
            Button button = getButton(id);
            if (!button.isEnabled()) throw new AssertionError(button.getText() + " disabled");
            button.notifyListeners(SWT.Selection, null);
        }
    }

    private static void expect(Object expected, Object actual) {
        if (!expected.equals(actual)) throw new AssertionError("expected " + expected + ", got " + actual);
    }

    private static Object get(Object context, String name) throws Exception {
        return context.getClass().getMethod("get" + name).invoke(context);
    }

    private static void selectSecond(Dialog dialog, boolean msa) throws Exception {
        Button target = (Button) dialog.field(msa ? "radioMSA2" : "radioPortalSite");
        Display display = Display.getCurrent();
        while (display.readAndDispatch()) { /* allow GTK to place the dialog */ }
        var point = target.toDisplay(10, target.getSize().y / 2);
        Process mouse = new ProcessBuilder("xdotool", "mousemove", Integer.toString(point.x),
                Integer.toString(point.y), "click", "1").inheritIO().start();
        boolean done;
        do {
            done = mouse.waitFor(5, TimeUnit.MILLISECONDS);
            while (display.readAndDispatch()) { /* deliver native mouse events */ }
        } while (!done);
        expect(0, mouse.exitValue());
        expect(true, target.getSelection());
        expect(msa ? "msa-config.zip" : "egovframe-template-portal.zip", get(dialog.field("context"), "DefaultExampleFile"));
    }

    private static void exercise(String id) throws Exception {
        System.out.println("WIZARD " + id);
        boolean template = id.equals(CLASSIC) || id.equals(MSA);
        boolean maven = !id.equals(MSA) && !id.endsWith("egovboottemplateprojectwizard");
        boolean device = id.endsWith("newdeviceapi");
        Dialog dialog = new Dialog(id);
        try {
            if (template) selectSecond(dialog, id.equals(MSA));
            // Web wizards have an optional example page after the input page.
            if (id.endsWith("templateprojectwizard")) dialog.advanceToInputs();
            Object context = dialog.field("context");
            Text name = (Text) dialog.field("projectNameText");
            Text location = (Text) dialog.field("locationPathText");
            Button defaults = (Button) dialog.field("useDefaultWorkspaceLocationButton");
            name.setText("final.name.sample");
            dialog.checkFinish(true);
            defaults.setSelection(false);
            defaults.notifyListeners(SWT.Selection, null);
            String external = Path.of(System.getProperty("user.home"), "outside").toString();
            location.setText(external);
            // DeviceAPI validates a fixed URI rather than the external path (issue #7).
            // Check its input here and the saved workspace location after switching back.
            if (device) {
                expect(external, get(dialog.getCurrentPage(), "WebLocationPath").toString());
            } else {
                expect(external, get(context, "LocationPath").toString());
            }
            defaults.setSelection(true);
            defaults.notifyListeners(SWT.Selection, null);
            expect(Platform.getLocation(), get(context, device ? "WebLocationPath" : "LocationPath"));
            if (maven) {
                Text group = (Text) dialog.field("groupIdText");
                expect("final.name", group.getText());
                group.setText("");
                dialog.checkFinish(false);
                group.setText("org.custom");
            }
            if (template) {
                dialog.navigate(IDialogConstants.BACK_ID);
                dialog.navigate(IDialogConstants.NEXT_ID);
                expect(get(context, "TemplateProjectTitle"), dialog.getCurrentPage().getDescription());
                expect(id.equals(MSA) ? "msa-config.zip" : "egovframe-template-portal.zip", get(context, "DefaultExampleFile"));
            }
            dialog.checkFinish(true);
            expect("final.name.sample", get(context, device ? "WebProjectName" : "ProjectName"));
            if (maven) {
                expect("org.custom", get(context, "GroupId"));
                expect("sample", get(context, "ArtifactId"));
            }
            if (id.equals(CLASSIC)) {
                dialog.navigate(IDialogConstants.FINISH_ID);
                expect(true, dialog.getShell() == null);
                verifyPortal();
            }
        } finally {
            if (dialog.getShell() != null) dialog.close();
        }
    }

    private static void verifyPortal() throws Exception {
        var project = ResourcesPlugin.getWorkspace().getRoot().getProject("final.name.sample");
        Path dir = project.getLocation().toFile().toPath();
        String pom = Files.readString(dir.resolve("pom.xml"));
        expect(true, pom.contains("<groupId>org.custom</groupId>"));
        expect(true, pom.contains("<artifactId>sample</artifactId>"));
        var url = Platform.getBundle("egovframework.dev.imp.ide").getEntry("examples/egovframe-template-portal.zip");
        try (var zip = new ZipFile(Path.of(FileLocator.toFileURL(url).toURI()).toFile())) {
            for (var entry : java.util.Collections.list(zip.entries())) {
                if (entry.isDirectory() || entry.getName().equals("pom.xml")) continue;
                try (var stream = zip.getInputStream(entry)) {
                    if (!java.util.Arrays.equals(stream.readAllBytes(), Files.readAllBytes(dir.resolve(entry.getName())))) {
                        throw new AssertionError("Portal content mismatch: " + entry.getName());
                    }
                }
            }
        }
    }
}
