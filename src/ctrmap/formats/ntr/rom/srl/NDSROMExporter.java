package ctrmap.formats.ntr.rom.srl;

import java.io.IOException;
import xstandard.fs.FSFile;
import xstandard.fs.VFSFile;
import xstandard.fs.accessors.MemoryFile;
import xstandard.fs.accessors.ProxyFile;
import xstandard.fs.accessors.arc.ArcFile;
import xstandard.fs.accessors.arc.ArcInput;

/**
 * Builds an NDS ROM from a CTRMap virtual filesystem without requiring Swing.
 */
public final class NDSROMExporter {

	private NDSROMExporter() {
	}

	/**
	 * Merges a CTRMap base filesystem with its overlay and writes a new ROM.
	 *
	 * @param sourceRoot Root of the CTRMap virtual filesystem.
	 * @param outputRom Destination .nds file.
	 * @throws IOException If the merged filesystem cannot be read or written.
	 */
	public static void exportROM(VFSFile sourceRoot, FSFile outputRom) throws IOException {
		if (sourceRoot == null) {
			throw new IllegalArgumentException("sourceRoot must not be null");
		}
		if (outputRom == null) {
			throw new IllegalArgumentException("outputRom must not be null");
		}

		MemoryFile romRoot = new MemoryFile("__ROM");
		mergeVFS(romRoot, sourceRoot);
		NDSROM.buildROM(romRoot, outputRom);
	}

	private static void mergeVFS(MemoryFile destination, VFSFile source) {
		for (VFSFile child : source.listFiles()) {
			FSFile overlay = child.getOvFile();
			FSFile base = child.getBaseFile();

			if (base == null || !base.exists()) {
				destination.linkChild(new ProxyFile(
					overlay,
					overlay.getPathRelativeTo(source.getVFS().getOvFSRoot())
				));
				continue;
			}

			if (!overlay.exists()) {
				destination.linkChild(new ProxyFile(
					base,
					base.getPathRelativeTo(source.getVFS().getBaseFSRoot())
				));
				continue;
			}

			if (base instanceof ArcFile) {
				ArcFile archive = (ArcFile) base;
				ArcInput[] inputs = source.getVFS().getArcInputs(overlay, overlay).toArray(new ArcInput[0]);
				if (inputs.length > 0) {
					MemoryFile mergedArchive = new MemoryFile(archive.getName(), archive.getBytes());
					ArcFile writableArchive = new ArcFile(mergedArchive, source.getVFS().getArcFileAccessor());
					source.getVFS().getArcFileAccessor().writeToArcFile(writableArchive, null, inputs);
					archive = writableArchive;
				}
				destination.linkChild(new ProxyFile(
					archive.getSource(),
					base.getPathRelativeTo(source.getVFS().getBaseFSRoot())
				));
			} else if (base.isDirectory()) {
				MemoryFile childDestination = destination.createChildDir(base.getName());
				mergeVFS(childDestination, child);
			} else {
				destination.linkChild(new ProxyFile(
					overlay,
					overlay.getPathRelativeTo(source.getVFS().getOvFSRoot())
				));
			}
		}
	}
}
