/*
 * Copyright 2008-2009 the original author or authors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package egovframework.boot.dev.imp.ide.wizards.operation;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFileAttributeView;
import java.nio.file.attribute.PosixFilePermission;
import java.util.zip.ZipFile;

import org.eclipse.core.runtime.CoreException;
import org.eclipse.core.runtime.IStatus;
import org.eclipse.core.runtime.OperationCanceledException;
import org.eclipse.osgi.util.NLS;

import egovframework.boot.dev.imp.ide.common.BootIdeMessages;

final class MsaProjectChecks {
	private MsaProjectChecks() {
	}

	static void checkBeforeCreation(ZipFile template, Path target) throws IOException {
		if (template.getEntry("build.gradle") == null || template.getEntry("settings.gradle") == null) {
			throw new IOException(NLS.bind(BootIdeMessages.msaInvalidTemplate, template.getName()));
		}
		if (Files.exists(target)) {
			try (var entries = Files.newDirectoryStream(target)) {
				if (entries.iterator().hasNext()) {
					throw new IOException(NLS.bind(BootIdeMessages.msaProjectNotEmpty, target));
				}
			}
		}
	}

	static void ensureWrapperExecutable(Path wrapper) throws IOException {
		var view = Files.getFileAttributeView(wrapper, PosixFileAttributeView.class, LinkOption.NOFOLLOW_LINKS);
		if (view == null) {
			return;
		}

		// Keep the file's read/write permissions and only grant execution to existing readers.
		var permissions = view.readAttributes().permissions();
		if (permissions.contains(PosixFilePermission.OWNER_READ)) {
			permissions.add(PosixFilePermission.OWNER_EXECUTE);
		}
		if (permissions.contains(PosixFilePermission.GROUP_READ)) {
			permissions.add(PosixFilePermission.GROUP_EXECUTE);
		}
		if (permissions.contains(PosixFilePermission.OTHERS_READ)) {
			permissions.add(PosixFilePermission.OTHERS_EXECUTE);
		}
		view.setPermissions(permissions);
	}

	static void checkSynchronization(IStatus status) throws CoreException {
		if (status.matches(IStatus.CANCEL) || status.getException() instanceof OperationCanceledException) {
			throw new OperationCanceledException();
		}
		// Buildship can return a connection failure as a warning with an exception.
		if (status.matches(IStatus.ERROR) || (status.matches(IStatus.WARNING) && status.getException() != null)) {
			throw new CoreException(status);
		}
		for (IStatus child : status.getChildren()) {
			checkSynchronization(child);
		}
	}
}
