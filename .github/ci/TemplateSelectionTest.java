import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import org.eclipse.jface.wizard.WizardPage;
import org.eclipse.swt.SWT;
import org.eclipse.swt.layout.FillLayout;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swt.widgets.Text;

public abstract class TemplateSelectionTest {
    final List<Button> radios = new ArrayList<>();
    final List<Text> previews = new ArrayList<>();

    public static void main(String[] args) throws Exception {
        Display display = new Display();
        try {
            new MsaSelectionTest().run(display, Path.of(args[0]));
            new ClassicSelectionTest().run(display, Path.of(args[1]));
        } finally {
            display.dispose();
        }
    }

    abstract void run(Display display, Path plugin) throws Exception;
    abstract void checkTemplate(int index, String label);

    final void exercise(Display display, WizardPage page, int count, int previewCount) throws Exception {
        // Host just the production JFace page, without starting the Eclipse workspace or WTP.
        Shell shell = new Shell(display);
        try {
            String name = getClass().getSimpleName();
            shell.setText(name);
            shell.setLayout(new FillLayout());
            page.createControl(shell);
            findControls((Composite) page.getControl());
            expect(name + " template count", count, radios.size());
            expect(name + " preview count", previewCount, previews.size());
            checkTemplate(0, "default: ");
            shell.setSize(900, 800);
            shell.open();
            input("search", "--sync", "--onlyvisible", "--name", name, "windowfocus", "--sync");
            for (int i = 0; i < radios.size(); i++) click(i);
            click(0);
        } finally {
            shell.dispose();
        }
    }

    private void findControls(Composite parent) {
        for (Control child : parent.getChildren()) {
            if (child instanceof Button b && (b.getStyle() & SWT.RADIO) != 0) radios.add(b);
            if (child instanceof Text text && (text.getStyle() & SWT.READ_ONLY) != 0) previews.add(text);
            if (child instanceof Composite group) findControls(group);
        }
    }

    private void click(int index) throws Exception {
        Button button = radios.get(index);
        var point = button.toDisplay(10, button.getSize().y / 2);
        input("mousemove", Integer.toString(point.x), Integer.toString(point.y), "click", "--delay", "1", "1");
        check(index, "mouse");
    }

    private static void input(String... args) throws IOException, InterruptedException {
        ProcessBuilder command = new ProcessBuilder("xdotool");
        command.command().addAll(List.of(args));
        Process process = command.inheritIO().start();
        Display display = Display.getCurrent();
        // Let GTK map the shell and handle events while xdotool waits for focus or sends keys.
        boolean done;
        do {
            done = process.waitFor(5, TimeUnit.MILLISECONDS);
            while (display.readAndDispatch()) {
                // Drain queued SWT events before checking the resulting selection.
            }
        } while (!done);
        expect(command.command().toString(), 0, process.exitValue());
    }

    private void check(int index, String action) {
        String label = action + " " + radios.get(index).getText() + ": ";
        for (int i = 0; i < radios.size(); i++) {
            expect(label + radios.get(i).getText(), i == index, radios.get(i).getSelection());
        }
        checkTemplate(index, label);
    }

    static ZipEntry entry(ZipFile zip, String name) {
        ZipEntry entry = zip.getEntry(name);
        if (entry == null) throw new AssertionError("Missing " + name + " in " + zip.getName());
        return entry;
    }

    static void expect(String label, Object expected, Object actual) {
        if (!expected.equals(actual)) {
            throw new AssertionError(label + ": expected " + expected + ", got " + actual);
        }
    }
}
