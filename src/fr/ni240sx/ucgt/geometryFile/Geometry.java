package fr.ni240sx.ucgt.geometryFile;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import fr.ni240sx.ucgt.compression.CompressedData;
import fr.ni240sx.ucgt.compression.Compression;
import fr.ni240sx.ucgt.compression.CompressionLevel;
import fr.ni240sx.ucgt.compression.CompressionType;
import fr.ni240sx.ucgt.geometryFile.geometry.*;
import fr.ni240sx.ucgt.geometryFile.gui.CustomProgressBar;
import fr.ni240sx.ucgt.geometryFile.io.GLTF;
import fr.ni240sx.ucgt.geometryFile.io.VertexData3;
import fr.ni240sx.ucgt.geometryFile.io.WavefrontOBJ;
import fr.ni240sx.ucgt.geometryFile.io.ZModelerZ3D;
import fr.ni240sx.ucgt.geometryFile.part.AutosculptLink;
import fr.ni240sx.ucgt.geometryFile.part.AutosculptLinking;
import fr.ni240sx.ucgt.geometryFile.part.AutosculptZones;
import fr.ni240sx.ucgt.geometryFile.part.MPoint;
import fr.ni240sx.ucgt.geometryFile.part.MPointPositionCube;
import fr.ni240sx.ucgt.geometryFile.part.TextureUsage;
import fr.ni240sx.ucgt.geometryFile.part.mesh.Material;
import fr.ni240sx.ucgt.geometryFile.part.mesh.Shader;
import fr.ni240sx.ucgt.geometryFile.part.mesh.Triangle;
import fr.ni240sx.ucgt.geometryFile.part.mesh.Vertex;
import static fr.ni240sx.ucgt.geometryFile.part.mesh.Vertex.*;
import fr.ni240sx.ucgt.geometryFile.sorters.MPointPosSorterName;
import fr.ni240sx.ucgt.geometryFile.sorters.MPointSorterName;
import fr.ni240sx.ucgt.geometryFile.sorters.MaterialsSorterGlobalList;
import fr.ni240sx.ucgt.geometryFile.sorters.MaterialsSorterName;
import fr.ni240sx.ucgt.geometryFile.sorters.PartSorterBinKey;
import fr.ni240sx.ucgt.geometryFile.sorters.PartSorterLodKitName;
import fr.ni240sx.ucgt.geometryFile.textures.TPK;
import fr.ni240sx.ucgt.shared.Block;
import fr.ni240sx.ucgt.shared.BlockType;
import fr.ni240sx.ucgt.shared.Hash;
import fr.ni240sx.ucgt.shared.Padding;
import fr.ni240sx.ucgt.shared.UnknownBlock;
import fr.ni240sx.ucgt.shared.Utils;
import fr.ni240sx.ucgt.shared.Versions;
import fr.ni240sx.ucgt.streamEditor.regionBlocks.TrackStreamingSections;
import javafx.util.Pair;
import fr.ni240sx.ucgt.geometryFile.settings.*;

public class Geometry implements Block {

	@Override
	public BlockType getBlockID() {return BlockType.Geometry;}
	
	public GeomHeader geomHeader;
	public List<Part> parts = new ArrayList<>();//Collections.synchronizedList(new ArrayList<Part>());
	public List<Material> materials = new ArrayList<>();//Collections.synchronizedList(new ArrayList<Material>());
	public List<MPoint> mpointsAll = new ArrayList<>();//Collections.synchronizedList(new ArrayList<MPoint>());
	public List<MPointPositionCube> mpointsPositions = new ArrayList<>();//Collections.synchronizedList(new ArrayList<MPoint>());
	public List<AutosculptLinking> asLinking = new ArrayList<>();//Collections.synchronizedList(new ArrayList<AutosculptLinking>());
	
	public ArrayList<String> forceAsFixOnParts = new ArrayList<>();
	public ArrayList<Pair<String,String>> renameParts = new ArrayList<>();
	public ArrayList<ArrayList<String>> copyParts = new ArrayList<>();
	public ArrayList<String> deleteParts = new ArrayList<>();
	public ArrayList<RenderPriority> priorities = new ArrayList<>();
	
	
	public String carname = UNDETERMINED_CARNAME;
	public static final String UNDETERMINED_CARNAME = "UNDETERMINED";
	
	public static boolean USE_MULTITHREADING = true;

	public CompressionType defaultCompressionType = null; //CompressionType.RawDecompressed;
	public CompressionLevel defaultCompressionLevel = CompressionLevel.High;
	
//	public boolean LOAD_removeUselessAutosculptParts = false;

	public boolean SAVE_useOffsetsTable = true;
	public boolean SAVE_removeUselessAutosculptParts = true;
	public boolean SAVE_optimizeMaterials = true;
	public boolean SAVE_sortEverythingByName = true;
	public boolean SAVE_fixAutosculptNormals = true;
	public boolean SAVE_removeInvalid = true;
	public boolean SAVE_copyMissingLODs = false;
	public boolean SAVE_copyLOD_D = false;
	public boolean SAVE_protectModel = false;
	public boolean SAVE_processParts = true;
	public boolean SAVE_checkModel = false;
	public boolean SAVE_autoReplaceWorldLODs = true;
	public boolean SAVE_makeDataBlock = false;

	public int VertexColorBrightnessMin = 0;
	public int VertexColorBrightnessMax = 255;
	public int VertexColorBrightnessFactor = 150;
	public float VertexColorBrightnessNormalOffset = 0.8f;
	public int VertexColorBrightnessMinWheel = 20;
	public int VertexColorBrightnessMaxWheel = 255;
	public int VertexColorBrightnessFactorWheel = 150;
	public float VertexColorBrightnessNormalOffsetWheel = 0.8f;

	public boolean IMPORT_importVertexColors = true;
	public boolean IMPORT_calculateVertexColors = false;
	public SettingsImport_Tangents IMPORT_Tangents = SettingsImport_Tangents.HIGH;
	public boolean IMPORT_flipV = false;
	
	public boolean isImported = false;
	
	public Platform platform = Platform.PC;
	
	public static final String[] ALL_SUPPORTED_IO_EXTENSIONS = { WavefrontOBJ.FileExtension, ZModelerZ3D.FileExtension, GLTF.FileExtension_glb, GLTF.FileExtension_gltf };
	
	//---------------------------------------------------------------------------------------------------
	//
	//										CONSTRUCTORS
	//
	//---------------------------------------------------------------------------------------------------
	
	public Geometry(ByteBuffer in) throws Exception {
		in.order(ByteOrder.LITTLE_ENDIAN);
//		in.getInt(); //ID // with this it cannot be read as a normal block
		var blockLength = in.getInt();
		var blockStart = in.position();
		Block.read(in); //skip padding block
		
		// read the header, if this goes wrong the file is probably corrupted or smth
//		geomHeader = (GeomHeader) Block.read(in);
		in.getInt();
		geomHeader = new GeomHeader(in);
		
		if (geomHeader.geomData != null) {
			for (var d : geomHeader.geomData.datas.entrySet()) {
				readConfigLine(d.getKey()+" "+d.getValue(), 0);
			}
		}
		
		if (geomHeader.partsOffsets == null) {
			//decompressed parts in the Geometry without offsets
			SAVE_useOffsetsTable = false;
			SAVE_removeInvalid = false; //this is meant for car geometries
			SAVE_copyMissingLODs = false;
			SAVE_copyLOD_D = false;
			defaultCompressionType = CompressionType.RawDecompressed;
			while (in.position() < blockStart+blockLength) {
				in.getInt();
				parts.add(new Part(in));
			}
		} else {		
			//load from offsets
			SAVE_useOffsetsTable = true;
			offsets: for (var o : geomHeader.partsOffsets.partOffsets) { //.values()
				ByteBuffer dataWriter = null;
				try {
					if (o.isCompressed == 512) {
						byte[] partData = new byte[o.sizeDecompressed];
						dataWriter = ByteBuffer.wrap(partData);
						
						in.position(o.offset -8+blockStart); //-4 because we don't have the full file header here
						//loops on the one or multiple compressed blocks
						while (in.position() < o.offset -8+blockStart + o.sizeCompressed) {
							CompressedData d = (CompressedData) Block.read(in);
							var decomp = Compression.decompress(d.data);
							if (decomp==null) continue offsets;
							dataWriter.put(d.decompressionOffset, decomp);
							if (defaultCompressionType == null) defaultCompressionType = CompressionType.get(String.valueOf(new char[] {(char)(d.data[0]), (char)(d.data[1]), (char)(d.data[2]), (char)(d.data[3])}));
						}
						
						dataWriter.position(4);
						parts.add(new Part(dataWriter));	
					} else {
						in.position(o.offset -8+blockStart);
						in.getInt();
						parts.add(new Part(in));
						if (defaultCompressionType == null) defaultCompressionType = CompressionType.RawDecompressed;
					}
				} catch (Exception e) {
					e.printStackTrace();
					if (dataWriter != null) {
						try {
							File f;
							var fos = new FileOutputStream(f = new File(geomHeader.geomInfo.filename + "-"+ String.format("0x%08X",o.partKey)));
							fos.write(dataWriter.array());
							fos.close();
							System.out.println("Geometry: Dumped raw decompressed data in "+f.getAbsolutePath());
						} catch (@SuppressWarnings("unused") Exception e2) {}
					}
				}
			}
			
			// determines the compressiontype to put the right one for re-exporting
			// disabled for testing purposes
//			if (geomHeader.partsOffsets.partOffsets.get(0).isCompressed == 512) defaultCompressionType = CompressionType.RefPack;
//			else if (geomHeader.partsOffsets.partOffsets.get(0).isCompressed == 0) defaultCompressionType = CompressionType.RawDecompressed;

		}

		carname = null;
		for (var p : parts) {
			try {
				if (carname == null) {
					if (p.header.partName.contains("_KIT")) carname = p.header.partName.split("_KIT")[0];
				} else {
					//check that each part has the same car name
					if (p.header.partName.contains("_KIT")) {
						if (!carname.equals(p.header.partName.split("_KIT")[0])) {
							carname = null;
							break;
						}
					}
					
				}
			} catch (@SuppressWarnings("unused") Exception e) {
				//header is null
			}
		}
		if (carname == null) {
//			System.out.println("Could not determine car name.");
			carname = UNDETERMINED_CARNAME;
		}

		updateHashes();
		
		
		if (parts.size()>0) if (parts.get(0).mesh != null) platform = parts.get(0).mesh.platform;
		materials.clear();
		mpointsAll.clear();
		mpointsPositions.clear();

		for (var p : parts) {
			p.findName(carname);
			computeMatsList(p);
			globalizePartMarkers(p);
			
//				optimizeAutosculpt(toRemove, p); 
		}
		computeMarkersList();
//			if (LOAD_removeUselessAutosculptParts) for (var p : toRemove) {
//				System.out.println("Removing part "+p.header.partName);
//				parts.remove(p);
//			}

		// sort lists
		if (SAVE_sortEverythingByName) {
			if (geomHeader.partsOffsets != null) parts.sort(new PartSorterLodKitName()); //not necessary but makes the file look cleaner
			materials.sort(new MaterialsSorterName());
			for (var mpc : mpointsPositions) mpc.mpoints.sort(new MPointSorterName());
			mpointsPositions.sort(new MPointPosSorterName());
		}
		

		in.position(blockStart+blockLength);
	}

	public Geometry() {
		this.defaultCompressionType = CompressionType.RawDecompressed;
		this.geomHeader = new GeomHeader();
	}

	//---------------------------------------------------------------------------------------------------
	//
	//										I/O : LOAD
	//
	//---------------------------------------------------------------------------------------------------
	
	public static Geometry load(File f) throws Exception {
		FileInputStream fis = new FileInputStream(f);
		byte [] arr = new byte[(int)f.length()-4];
		fis.skipNBytes(4); //if this method is called on a file, we assume that the file is a geometry, therefore the first blockid can be skipped
		fis.read(arr);
		fis.close();
		return new Geometry(ByteBuffer.wrap(arr));
	}

	//---------------------------------------------------------------------------------------------------
	//
	//										I/O : SAVE
	//
	//---------------------------------------------------------------------------------------------------
	
	@Override
	public byte[] save(int currentPosition) throws IOException, InterruptedException {
		return save(currentPosition, null);
	}
	
	public byte[] save(int currentPosition, CustomProgressBar prog) throws IOException, InterruptedException {

//		if (prog != null) 
//			javafx.application.Platform.runLater(() -> {
//				prog.text.setText("Checking and preparing model...");
//				prog.progress.setProgress(-1);
//			});
//		prepare();
		long t = System.currentTimeMillis();
		
		// first compresses all parts to get their compressed and decompressed size
		// using RFPK compression but no blocks

		var progress = new AtomicInteger(0);
		
		if (SAVE_useOffsetsTable && defaultCompressionType != CompressionType.RawDecompressed) { //compress parts (eg traffic is not compressed)
			if (prog != null) 
			javafx.application.Platform.runLater(() -> {
				prog.text.setText("Compressing parts...");
				prog.progress.setProgress(0);
			});
			System.out.println("Compressing parts...");
			if (USE_MULTITHREADING) {
				ExecutorService pool = Executors.newFixedThreadPool(Runtime.getRuntime().availableProcessors());
				System.out.println("Using "+Runtime.getRuntime().availableProcessors()+" CPUs");
				
				for (final var p : parts){
				    pool.execute(() -> {
						try {
							if (prog != null) {
								javafx.application.Platform.runLater(() -> {
									prog.progress.setProgress(((double)progress.incrementAndGet())/parts.size());
									prog.text.setText("Compressing parts "+Math.round(100*((float)(progress.get())/parts.size()))+"%...");
//									prog.progress.setProgress(((double)parts.indexOf(p))/parts.size());
								});
							} else
								System.out.print("\rProgress " + Math.round(100*((float)(progress.incrementAndGet())/parts.size()))+ " %" );
//								System.out.print("\rProgress " + Math.round(100*((float)(parts.indexOf(p))/parts.size()))+ " %" );
							p.precompress(this);
						} catch (Exception e) {
							e.printStackTrace();
						}
					});
				}
				pool.shutdown();
				// wait for them to finish for up to one minute.
				pool.awaitTermination(10, TimeUnit.MINUTES);
			} else { // useful for debugging
				for (var p : parts) {
					p.precompress(this);
					if (prog != null) {
						javafx.application.Platform.runLater(() -> {
							prog.progress.setProgress(((double)parts.indexOf(p))/parts.size());
							prog.text.setText("Compressing parts "+Math.round(100*((float)(parts.indexOf(p))/parts.size()))+"%...");
						});
					} else
					System.out.print("\rProgress " + Math.round(100*((float)(parts.indexOf(p))/parts.size()))+ " %" );
				}
			}
			System.out.println("\nParts compressed in "+(System.currentTimeMillis()-t)+" ms.");
			t = System.currentTimeMillis();
		}

		if (prog != null) 
			javafx.application.Platform.runLater(() -> {
				prog.text.setText("Refreshing header...");
				prog.progress.setProgress(-1);
			});

		geomHeader.refresh(this);
		
		if (!SAVE_useOffsetsTable) {
			geomHeader.subBlocks.remove(geomHeader.partsOffsets);
			geomHeader.geomInfo.const02 = 0;
			geomHeader.geomInfo.const21 = 0;
			geomHeader.geomInfo.const22 = 0;
			geomHeader.geomInfo.const23 = 0;
			geomHeader.geomInfo.const24 = 0;
			geomHeader.subBlocks.add(new Geom_Unknown());
		}
		
		if (prog != null) 
			javafx.application.Platform.runLater(() -> {
				prog.text.setText("Writing file...");
				prog.progress.setProgress(-1);
			});

		var out = new ByteArrayOutputStream();

		var buf = ByteBuffer.wrap(new byte[8]); //16
		buf.order(ByteOrder.LITTLE_ENDIAN);
		if (SAVE_protectModel) buf.putInt(BlockType.Geom_Header.getKey());
		else buf.putInt(getBlockID().getKey());
		buf.putInt(-1); //length for later
		out.write(buf.array());

		out.write(Padding.makePadding(currentPosition+out.size(), 16));
		
		var headerPos = out.size();
		
		out.write(geomHeader.save(0)); //temporary without offsets

		
		for (var p : parts) {
			if (SAVE_useOffsetsTable) Padding.makePadding(out);
			if (SAVE_useOffsetsTable) geomHeader.partsOffsets.setOffset(p, out.size());
			if (SAVE_useOffsetsTable && this.defaultCompressionType != CompressionType.RawDecompressed)	{
				out.write(new CompressedData(p.compressedData, p.decompressedLength, 0, 0).save(0)); //decompOffset and suppChunkOffset both set to 0 because no chunks
			} else {
				var length = out.size();
				out.write(p.save(currentPosition+out.size()));
				if (SAVE_useOffsetsTable) geomHeader.partsOffsets.setLengths(p, out.size()-length);
			}
		}
	
		buf = ByteBuffer.wrap(out.toByteArray());
		buf.order(ByteOrder.LITTLE_ENDIAN);
		buf.position(4);
		buf.putInt(out.size()-8); //size

		buf.position(headerPos);
		if (SAVE_useOffsetsTable) buf.put(geomHeader.save(0)); //save the header again, this time with correct offsets

//		System.out.println("File prepared in "+(System.currentTimeMillis()-t)+" ms.");
		return buf.array();
	}

	public void save(File f) throws IOException, InterruptedException{
		save(f, null);
	}

	public void save(File f, CustomProgressBar prog) throws IOException, InterruptedException {
		long t = System.currentTimeMillis();
		System.out.println("Saving geometry...");
		var save = save(0, prog);
		var fos = new FileOutputStream(f);
		fos.write(save);
		fos.close();		
		System.out.println("Geom saved in "+(System.currentTimeMillis()-t)+" ms.");
	}
	
	//---------------------------------------------------------------------------------------------------
	//
	//										I/O : EXPORT
	//
	//---------------------------------------------------------------------------------------------------
	
	/**
	 * Writes a configuration file for this geometry
	 * @param f the file to write the config to
	 * @throws IOException
	 */
	public void writeConfig(File f) throws IOException {
		var bw = new BufferedWriter(new FileWriter(f));
		
		if (!carname.equals(UNDETERMINED_CARNAME)) bw.write("=== CONFIGURATION FILE FOR CAR "+carname+" ===\n");
		else bw.write("=== CONFIGURATION FILE  ===\n");
		bw.write("UCGT v"+Versions.geom_version+" by needeka\n"
				+ "\n--- Settings ---\n");
		
		
		if (new File(Versions.geomDefaultConfig).isFile()) { //read base settings
			if (!carname.equals(UNDETERMINED_CARNAME)) bw.write("SETTING	CarName="+this.carname+"\n");
			var br = new BufferedReader(new FileReader(new File(Versions.geomDefaultConfig)));
			String l;
			while ((l=br.readLine())!=null) {
				if (l.startsWith("SETTING")) {
					for (var s1 : l.split("	")) for (var s2 : s1.split(" ")) if (s2.contains("=")) {
						var setting = s2.split("=")[0];
						var value = s2.split("=")[1];
						
						if (setting.equals("CarName")) {
						} else if (l.contains("always")) {
							bw.write("SETTING	"+setting+"="+getSetting(setting)+"\n");
						} else if (l.contains("nondefault")) {
							if (!value.equals(getSetting(setting).toString()))
								bw.write("SETTING	"+setting+"="+getSetting(setting)+"\n");
						}

					}
				}
			}//loop on config file lines
			br.close();
		} else {
			if (!carname.equals(UNDETERMINED_CARNAME)) bw.write("SETTING	CarName="+this.carname+"\n");
			if (platform != Platform.PC) bw.write("SETTING	Platform="+platform.getName()+"\n");
			if (SAVE_useOffsetsTable) bw.write("SETTING	UseMultithreading="+USE_MULTITHREADING+"\n"
					+ "SETTING	CompressionType="+defaultCompressionType+"\n"
					+ "SETTING	CompressionLevel="+defaultCompressionLevel.getName()+"\n");
			else bw.write("SETTING	UseOffsetsTable=false\n");
			bw.write("SETTING	VertexColors=");
			if (IMPORT_importVertexColors) bw.write("Import\n");
			else if (IMPORT_calculateVertexColors) bw.write("Calculate\n");
			else bw.write("Off\n");
			bw.write("SETTING	Tangents="+IMPORT_Tangents.getName()+"\n");
			if (SAVE_useOffsetsTable) bw.write("SETTING	RemoveUselessAutosculpt="+SAVE_removeUselessAutosculptParts+"\n");
			bw.write("SETTING	OptimizeMaterials="+SAVE_optimizeMaterials+"\n");
			if (SAVE_useOffsetsTable) bw.write("SETTING	FixAutosculptNormals="+SAVE_fixAutosculptNormals+"\n");
			bw.write("SETTING	RemoveInvalid="+SAVE_removeInvalid+"\n");
			if (SAVE_useOffsetsTable) bw.write("SETTING	CopyMissingLODs="+SAVE_copyMissingLODs+"\n");
			if (SAVE_useOffsetsTable) bw.write("SETTING	MakeLodD="+SAVE_copyLOD_D+"\n");
			if (SAVE_useOffsetsTable) bw.write("SETTING	CheckModel=true\n");
			if (!geomHeader.geomInfo.filename.equals("GEOMETRY.BIN") && !geomHeader.geomInfo.filename.contains("NFS-CarToolkit") && !geomHeader.geomInfo.filename.contains("Compiled with UCGT")) bw.write("SETTING	FileName="+geomHeader.geomInfo.filename+"\n");
			if (!geomHeader.geomInfo.blockname.equals("DEFAULT") && !geomHeader.geomInfo.blockname.equals("TOOLKIT")) bw.write("SETTING	BlockName="+geomHeader.geomInfo.blockname+"\n");
		}
		
		
		bw.write("\n--- Materials ---\n");
		//MATERIAL	MATNAME	MATSHADER=ShaderUsage[...]	defTex=DEFAULTTEXTURE	flags=0XFLAGS000	DIFFUSE=DIFFUSE_TEX	...
		for (var m : materials) {
			bw.write(m.toConfig(carname)+"\n");
		}
		
		if (mpointsPositions.size() != 0) {
			bw.write("\n--- Position markers ---\n");
			for (var mpc : mpointsPositions) for (var mp : mpc.mpoints) bw.write(mp.toConfig());
		}
		
		var hasAsLinking = false;
		for (var p : parts) if (p.asLinking != null) {
			hasAsLinking = true;
			break;
		}
		if (hasAsLinking) {
			bw.write("\n--- Autosculpt links ---\n"); //only links, autosculpt zones can be automated and renaming them really would be pointless
			for (var p : parts) if (p.asLinking != null) bw.write(p.asLinking.toConfig(this, p)+"\n");
		}
		
		bw.close();
	}
	
	public static void dumpStream(String stream, String dumpfolder, String format, List<String> filters) throws FileNotFoundException, IOException {
		// DUMP STREAM FUNCTION \/
		
		Files.createDirectories(Paths.get(dumpfolder));
		
		File f = new File(stream);
		FileInputStream fis = new FileInputStream(f);		
		File region = new File(new File(stream).getParent() + File.separator + new File(stream).getName().replace("STREAM", ""));
		if (f.getCanonicalFile().equals(region.getCanonicalFile())) region = null;
		
		if (region != null && region.isFile()) {
			TrackStreamingSections offsets = null;
			{
				//find chunk offsets in region
				ArrayList<Block> l8rBlocks = null;
				Block.doNotRead.put(BlockType.ChunksEmpty, true);
				Block.doNotRead.put(BlockType.ChunksTrackPathZones, true);
				Block.doNotRead.put(BlockType.ChunksPositionMarkers, true);
				Block.doNotRead.put(BlockType.VisibleSections, true);
				Block.doNotRead.put(BlockType.VisibleSections_Info, true);
				Block.doNotRead.put(BlockType.VisibleSections_Boundaries, true);
				Block.doNotRead.put(BlockType.ChunksElevationRules, true);
				Block.doNotRead.put(BlockType.ChunksLoadingSections, true);
				Block.doNotRead.put(BlockType.VisibleSections_Relations, true);
				Block.doNotRead.put(BlockType.ChunksSceneryOverrideInfos, true);
				Block.doNotRead.put(BlockType.ChunksSceneryGroups, true);
				Block.doNotRead.put(BlockType.ChunksSceneryHierarchies, true);
				Block.doNotRead.put(BlockType.SceneryHierarchy, true);
				Block.doNotRead.put(BlockType.CarpWorldGrid, true);
				Block.doNotRead.put(BlockType.BoundsPack, true);
				Block.doNotRead.put(BlockType.CarCollisions, true);
				Block.doNotRead.put(BlockType.TrackPathBarriers, true);
				FileInputStream fisL8r = new FileInputStream(region);
				byte[] L8rToBytes = new byte[(int) region.length()];
				fisL8r.read(L8rToBytes);
				fisL8r.close();
				
				l8rBlocks = new ArrayList<>();
				var l8rBB = ByteBuffer.wrap(L8rToBytes);
				l8rBB.order(ByteOrder.LITTLE_ENDIAN);
				while (l8rBB.remaining()>8) {
					try {
						var b = Block.read(l8rBB);
						l8rBlocks.add(b);
						if (b.getBlockID() == BlockType.ChunksOffsets) {
							offsets = (TrackStreamingSections) b;
						}
					} catch (Exception e) {
						e.printStackTrace();
					}
				}
				Block.doNotRead.clear();
			}
			
			if (offsets != null) {
				long currentPositionIn = 0;
				for (var chunk : offsets) {
					if (currentPositionIn < chunk.FileOffset) { //if there was preexisting padding
						currentPositionIn += fis.skip(chunk.FileOffset - currentPositionIn);
					}
					
					byte[] chunkBytes = new byte[chunk.CompressedSize];
					fis.read(chunkBytes);
					currentPositionIn += chunk.CompressedSize;
					
					
					
					var bb = ByteBuffer.wrap(chunkBytes);
					bb.order(ByteOrder.LITTLE_ENDIAN);
					if (chunk.Size != chunk.CompressedSize) {
						byte[] partData = new byte[chunk.Size];
						var dataWriter = ByteBuffer.wrap(partData);
						dataWriter.order(ByteOrder.LITTLE_ENDIAN);

						
						//loops on the one or multiple compressed blocks (usually RefPack, 32768 bytes each)
						while (bb.hasRemaining()) {
							try {
								CompressedData d = (CompressedData) Block.read(bb);
								var decomp = Compression.decompress(d.data);
		//						if (decomp==null) continue offsets;
								dataWriter.put(d.decompressionOffset, decomp);
							} catch (Exception e) {
								e.printStackTrace();
							}
						}
						
						dataWriter.position(0);
						bb = dataWriter;
					}

					while (bb.hasRemaining()) {
						var blockID = bb.getInt(bb.position());
						var blockLength = bb.getInt(bb.position()+4);
						var blockStart = bb.position() + 8;
						dumpBChunk(dumpfolder, format, filters, 0, bb.position(), chunk, blockID, bb); 
						bb.position(blockStart + blockLength);
					}
						
				}
				fis.close();
				return;
			}
		}
		
		int blockIndex=0;
		long inPos=0;
		
		//work on large files, don't put everything in memory
		while (fis.available() >= 8) {	//using blockIndex < 20 to read only a few, correct to read the whole file is fis.available() >= 8
			//read next block ID and length
			byte[] ID = new byte[4];
			byte[] length = new byte[4];
			fis.read(ID);
			fis.read(length);
			int blockID = Byte.toUnsignedInt(ID[0]) | 
					(Byte.toUnsignedInt(ID[1]) << 8) |
					(Byte.toUnsignedInt(ID[2]) << 16) |
					(Byte.toUnsignedInt(ID[3]) << 24);
			int blockLength = Byte.toUnsignedInt(length[0]) | 
					(Byte.toUnsignedInt(length[1]) << 8) |
					(Byte.toUnsignedInt(length[2]) << 16) |
					(Byte.toUnsignedInt(length[3]) << 24);
			byte[] block = new byte[blockLength+8];
			block[0] = ID[0];
			block[1] = ID[1];
			block[2] = ID[2];
			block[3] = ID[3];
			block[4] = length[0];
			block[5] = length[1];
			block[6] = length[2];
			block[7] = length[3];
			fis.read(block, 8, blockLength);
			
			var bb = ByteBuffer.wrap(block);
			bb.order(ByteOrder.LITTLE_ENDIAN);

			dumpBChunk(dumpfolder, format, filters, blockIndex, inPos, null, blockID, bb); 
//			else System.out.print("\rBlock #"+blockIndex+" : "+BlockType.get(blockID)+", ID="+String.format("0x%08X", blockID)+", length="+blockLength+", position="+inPos);
			
			inPos += blockLength + 8;
			blockIndex++;
		}
		
		fis.close();
	}

	public static void dumpBChunk(String dumpfolder, String format, List<String> filters, int blockIndex, long inPos,
			TrackStreamingSections.TrackStreamingSection chunk, int blockID, ByteBuffer bb) {
		if (blockID == BlockType.Geometry.getKey()) {
			try {
				var geom = (Geometry) Block.read(bb);
//					System.out.print("\rBlock #"+blockIndex+" : Geometry, length="+blockLength+", position="+inPos+", name="+geom.geomHeader.geomInfo.filename+", block name="+geom.geomHeader.geomInfo.blockname);

				boolean filterRead = true;
				// no filter set, anything is read; filters set, if we don't find one of them in either the file name or the blck name, then we skip
				for (var fil : filters) if (!geom.geomHeader.geomInfo.filename.contains(fil) && !geom.geomHeader.geomInfo.blockname.contains(fil)) {
					filterRead = false;
					break;
				}
				
//					if (filter == null || geom.geomHeader.geomInfo.filename.contains(filter) || geom.geomHeader.geomInfo.blockname.contains(filter)) {
				if (filterRead) {
					switch (format.toUpperCase()) {
					case "Z3D":
					case "ZMODELER2":
					case "ZM2":
						geom.writeConfig(new File(dumpfolder+geom.geomHeader.geomInfo.blockname+"-"+geom.geomHeader.geomInfo.filename+".ini"));
						ZModelerZ3D.save(geom, dumpfolder+geom.geomHeader.geomInfo.blockname+"-"+geom.geomHeader.geomInfo.filename);
						break;
					case "GLTF":
					case "GLB":
						geom.writeConfig(new File(dumpfolder+geom.geomHeader.geomInfo.blockname+"-"+geom.geomHeader.geomInfo.filename+".ini"));
						GLTF.save(geom, dumpfolder+geom.geomHeader.geomInfo.blockname+"-"+geom.geomHeader.geomInfo.filename, false);
						break;
					case "OBJ":
					case "WAVEFRONT":
						geom.writeConfig(new File(dumpfolder+geom.geomHeader.geomInfo.blockname+"-"+geom.geomHeader.geomInfo.filename+".ini"));
						WavefrontOBJ.save(geom, dumpfolder+geom.geomHeader.geomInfo.blockname+"-"+geom.geomHeader.geomInfo.filename);
						break;
					case "BIN":
					case "GEOMETRY":
					default:
						geom.save(new File(dumpfolder+geom.geomHeader.geomInfo.blockname+"-"+geom.geomHeader.geomInfo.filename));
					}
				}
				
			} catch (Exception e) {
				if (chunk != null && chunk.SectionName != null) System.out.println("Error dumping Geometry in chunk "+chunk.SectionName+" at "+inPos+" !");
				else System.out.println("Error dumping Geometry in block #"+blockIndex+" at "+inPos+" !");
				e.printStackTrace();
			}
		} else if (blockID == BlockType.TPK.getKey()) {
			try {
				var tpk = (TPK) Block.read(bb);
//					System.out.print("\rBlock #"+blockIndex+" : Geometry, length="+blockLength+", position="+inPos+", name="+geom.geomHeader.geomInfo.filename+", block name="+geom.geomHeader.geomInfo.blockname);

				boolean filterRead = true;
				// no filter set, anything is read; filters set, if we don't find one of them in either the file name or the blck name, then we skip
				for (var fil : filters) if (!tpk.header.info.filename.contains(fil) && !tpk.header.info.blockname.contains(fil)) {
					filterRead = false;
					break;
				}
				
				if (filterRead) {
					switch (format.toUpperCase()) {
					case "Z3D":
					case "ZMODELER2":
					case "ZM2":
					case "OBJ":
					case "WAVEFRONT":
					case "GLTF":
					case "GLB":
						tpk.exportToFolder(dumpfolder+tpk.header.info.blockname+"-"+tpk.header.info.filename, null);
						break;
					case "BIN":
					case "GEOMETRY":
					default:
						tpk.save(new File(dumpfolder+tpk.header.info.blockname+"-"+tpk.header.info.filename));
					}
				}
				
			} catch (Exception e) {
				if (chunk != null && chunk.SectionName != null) System.out.println("Error dumping TPK in chunk "+chunk.SectionName+" at "+inPos+" !");
				else System.out.println("Error dumping TPK in block #"+blockIndex+" at "+inPos+" !");
				e.printStackTrace();
			}
		} 
//		else {
//			bb.getInt();
//			bb.position(bb.position()+bb.getInt()); //skip block
//		}
	}
	
	//---------------------------------------------------------------------------------------------------
	//
	//										I/O : IMPORT
	//
	//---------------------------------------------------------------------------------------------------

	public static Geometry importFromFile(File modelFile) throws IOException, Exception {
		return importFromFile(modelFile, new File(modelFile.getPath().replace(modelFile.getName().split("\\.")[modelFile.getName().split("\\.").length-1], "ini")), null);
	}
	public static Geometry importFromFile(File modelFile, File configFile, File masterConfig) throws IOException, Exception {
		FileInputStream fis = new FileInputStream(modelFile);
		int signature = fis.read() | fis.read() << 8 | fis.read() << 16 | fis.read() << 24;
		fis.close();
		
		if (signature != WavefrontOBJ.OBJ_blender && signature != WavefrontOBJ.OBJ_UCGT 
				&& signature != ZModelerZ3D.Z3DM && signature != ZModelerZ3D.ZM2S 
				&& signature != GLTF.glTF_blender && signature != GLTF.glTF_BINARY 
				&& !modelFile.getName().endsWith(WavefrontOBJ.FileExtension) && !modelFile.getName().endsWith(GLTF.FileExtension_gltf)) {
			throw new Exception("Wrong file format ! Only Wavefront OBJ, glTF and ZModeler 2 Z3D are supported.");
		}
		long time = System.currentTimeMillis();
		System.out.println("Loading config from "+configFile.getName());
		Geometry geom = new Geometry();
		geom.readConfig(configFile, masterConfig);
		System.out.println("Config read in "+(System.currentTimeMillis()-time)+" ms.");
		time = System.currentTimeMillis();
		System.out.println("Importing meshes from "+modelFile.getName());
		if (signature == WavefrontOBJ.OBJ_blender || signature == WavefrontOBJ.OBJ_UCGT || modelFile.getName().endsWith(WavefrontOBJ.FileExtension)) 
			WavefrontOBJ.load(geom, modelFile);
		if (signature == ZModelerZ3D.Z3DM || signature == ZModelerZ3D.ZM2S) 
			ZModelerZ3D.load(geom, modelFile);
		if (signature == GLTF.glTF_blender || signature == GLTF.glTF_BINARY || modelFile.getName().endsWith(GLTF.FileExtension_gltf)) 
			GLTF.load(geom, modelFile);
		System.out.println("3D model converted in "+(System.currentTimeMillis()-time)+" ms.");			
		return geom;			
	}
	
	public static final int COMPRESSION_BLOCK_SIZE = 32768;
	
	public static void replaceInStream(String modelsDirectory, String streamFile, String l8rFile) throws Exception {
		// REPLACE IN STREAM \/
		
//		if (!modelsDirectory.endsWith("\\")) modelsDirectory += "\\";
		if (streamFile.contains("STREAM") && l8rFile == null) l8rFile = streamFile.replace("STREAM", "");
		
		new File(streamFile).renameTo(new File(streamFile.replace(".BUN", "").replace(".BIN", "")+".OLD")); //i'll read this file and transfer the data to a new file as it is read, to lower RAM usage which already gets high just with cars
		if (l8rFile != null) new File(l8rFile).renameTo(new File(l8rFile.replace(".BUN", "").replace(".BIN", "")+".OLD"));
		
		//eg X0 , eLabScenery_XOs_Sawhorse_1.bin -> "C:\Users\NI240SX\Documents\NFS\a MUCP\UCGT\STREAML8R_MW2 recompiled\X0-eLabScenery_XOs_Sawhorse_1.bin.z3d"

		/*
		 * AUTO REPLACE ALL LODS
		 * objects in A-F : "DEINST", only max lod 1A_00
		 * A-F is mostly chops and scenery without LODs
		 * A = L8_A
		 * B = L8_B
		 * C = L8_C
		 * D = L8_D
		 * E = L8_Interstate
		 * F = L8_FE
		 * 
		 * objects : letter = detail, some objects may not be found in lower lods ! eg SawHorse only in Y and X
		 * U = use 1B_00 (fallback to 1A_00 if it doesn't exist) and 1Z_00 (no fallback), except XOs (keep everything)
		 * W = use 1B_00 (fallback to 1A_00 if it doesn't exist) and 1Z_00 (no fallback), except XOs (keep everything)
		 * X = use 1B_00 (fallback to 1A_00 if it doesn't exist) and 1Z_00 (no fallback), except XOs (keep everything)
		 * Y = all LODs
		 * 
		 * Z = all LODs, only Z0
		 * 
		 */
		
		//new approach
		//actually load the geometries to save in memory
		//make a list of chunks to visit in the order they're saved in the file
		//skip directly to each of these blocks and save it back with proper padding and shit
		//for LODs, backup references to parts besides the geom and delete some from the list in the geom if needed, save, then add them back for the next round
		

//		HashMap<Pair<String,String>,ReplaceInStream> geometriesToReplace = new HashMap<>();
		HashMap<Pair<String,String>,Block> binBlocksToReplace = new HashMap<>();
		
		if (new File (modelsDirectory).isDirectory()) {
			var filesInDir = new File (modelsDirectory).list();
			for (var s : filesInDir) {
				try {
					if (new File(modelsDirectory + s).isFile()) {
						// decompiled 3D models
						if (s.toLowerCase(Locale.ROOT).endsWith(".ini")) {
							Geometry g;
							
							for (var ext : ALL_SUPPORTED_IO_EXTENSIONS) {
								if (new File(modelsDirectory + s.toLowerCase(Locale.ROOT).replace(".ini", ext)).exists()) {
									//check the INI for chunk and file name
									System.out.println(".INI and %s found : %s".formatted(ext.toUpperCase(), s));
									g = Geometry.importFromFile(new File(modelsDirectory + s.toLowerCase(Locale.ROOT).replace(".ini", ext)));
									checkForGeomConflict(binBlocksToReplace, s, g);
								}	
							}
						}
						
						// compiled Geometries and TPKs
						if (s.toLowerCase(Locale.ROOT).endsWith(".bin") || s.toLowerCase(Locale.ROOT).endsWith(".bun") || s.toLowerCase(Locale.ROOT).endsWith(".tpk") || s.toLowerCase(Locale.ROOT).endsWith(".mpk")) {
							var binFile = new File(modelsDirectory + s.toLowerCase(Locale.ROOT));
							var fis = new FileInputStream(binFile);
							var binFileToBytes = new byte[(int)binFile.length()];
							fis.read(binFileToBytes);
							fis.close();
							var bb = ByteBuffer.wrap(binFileToBytes);
							bb.order(ByteOrder.LITTLE_ENDIAN);

							Block b;
							while (bb.hasRemaining()) {
								b = Block.read(bb);
								if (b.getClass() == Geometry.class) {
									Geometry g = (Geometry) b;
									checkForGeomConflict(binBlocksToReplace, s, g);
								} 
								if (b.getClass() == TPK.class) {
									var tpk = (TPK) b;
									checkForTPKConflict(binBlocksToReplace, s, tpk);
								}
							}	
						}
					}
					
					//TPKs as folders (using UC support)
					if (s.contains("-") && new File(modelsDirectory + s).isDirectory()) {
						var tpk = new TPK(new File(modelsDirectory + s), 9);
						if (tpk.textures.size() > 0)
							checkForTPKConflict(binBlocksToReplace, s, tpk);
					}
					
				} catch (Exception e) {
					System.out.println("Error reading file "+s+" : "+e.getMessage());
					e.printStackTrace();
				}
			}
			
		} else {
			throw new Exception("The given models location isn't a directory !");
		}
		

		HashMap<Pair<String,String>,Block> merge = new HashMap<>();
		for (var p : binBlocksToReplace.entrySet()) {
			if(p.getValue().getClass() == Geometry.class && ((Geometry)p.getValue()).SAVE_autoReplaceWorldLODs && (p.getKey().getKey().startsWith("U") || p.getKey().getKey().startsWith("W") || p.getKey().getKey().startsWith("X") || p.getKey().getKey().startsWith("Y"))) {
				merge.put(new Pair<>("U"+p.getKey().getKey().substring(1), p.getKey().getValue()), p.getValue());
				merge.put(new Pair<>("W"+p.getKey().getKey().substring(1), p.getKey().getValue()), p.getValue());
				merge.put(new Pair<>("X"+p.getKey().getKey().substring(1), p.getKey().getValue()), p.getValue());
				merge.put(new Pair<>("Y"+p.getKey().getKey().substring(1), p.getKey().getValue()), p.getValue());
			}
			if(p.getValue().getClass() == TPK.class && (p.getKey().getKey().startsWith("Y"))) {
				merge.put(new Pair<>("U"+p.getKey().getKey().substring(1), p.getKey().getValue().replace("Y", "U")), ((TPK)p.getValue()).removeHighMipMapsUntilSize(32));
				merge.put(new Pair<>("W"+p.getKey().getKey().substring(1), p.getKey().getValue().replace("Y", "W")), ((TPK)p.getValue()).removeNHighMipMaps(2));
				merge.put(new Pair<>("X"+p.getKey().getKey().substring(1), p.getKey().getValue().replace("Y", "X")), ((TPK)p.getValue()).removeNHighMipMaps(1));
			}
		}
		for (var p : merge.entrySet()) {
			binBlocksToReplace.put(p.getKey(), p.getValue());
		}
		merge = null;
		ArrayList<String> blocksToEdit = new ArrayList<>();
		for (var p : binBlocksToReplace.keySet()) {
			String n = p.getKey();
			if (!blocksToEdit.contains(n)) blocksToEdit.add(n);

			//geom block sometimes does not correspond to the chunk name, this fix will be hardcoded for now
			if (n.startsWith("A") || n.startsWith("B") || n.startsWith("C") || n.startsWith("D") || n.startsWith("E") || n.startsWith("F")) {
				var prefix = n.substring(0, 1);
				var requested = Integer.parseInt(n.substring(1)) + 400;
				if (requested < 1000) {
					n = prefix + requested;
					if (!blocksToEdit.contains(n)) blocksToEdit.add(n);
				}
			}
		}
		
		

		File streamFileIn = new File(streamFile.replace(".BUN", "").replace(".BIN", "")+".OLD");
		File streamFileOut = new File(streamFile);
		
		File regionFileOut = null;
		ArrayList<Block> l8rBlocks = null;
		TrackStreamingSections offsets = null;
		if (l8rFile != null) {
			Block.doNotRead.put(BlockType.ChunksEmpty, true);
			Block.doNotRead.put(BlockType.ChunksTrackPathZones, true);
			Block.doNotRead.put(BlockType.ChunksPositionMarkers, true);
			Block.doNotRead.put(BlockType.VisibleSections, true);
			Block.doNotRead.put(BlockType.VisibleSections_Info, true);
			Block.doNotRead.put(BlockType.VisibleSections_Boundaries, true);
			Block.doNotRead.put(BlockType.ChunksElevationRules, true);
			Block.doNotRead.put(BlockType.ChunksLoadingSections, true);
			Block.doNotRead.put(BlockType.VisibleSections_Relations, true);
			Block.doNotRead.put(BlockType.ChunksSceneryOverrideInfos, true);
			Block.doNotRead.put(BlockType.ChunksSceneryGroups, true);
			Block.doNotRead.put(BlockType.ChunksSceneryHierarchies, true);
			Block.doNotRead.put(BlockType.SceneryHierarchy, true);
			Block.doNotRead.put(BlockType.CarpWorldGrid, true);
			Block.doNotRead.put(BlockType.BoundsPack, true);
			Block.doNotRead.put(BlockType.CarCollisions, true);
			Block.doNotRead.put(BlockType.TrackPathBarriers, true);
			File regionFileIn = new File(l8rFile.replace(".BUN", "").replace(".BIN", "")+".OLD");
			regionFileOut = new File(l8rFile);
			FileInputStream fisL8r = new FileInputStream(regionFileIn);
			byte[] L8rToBytes = new byte[(int) regionFileIn.length()];
			fisL8r.read(L8rToBytes);
			fisL8r.close();
			
			l8rBlocks = new ArrayList<>();
			var l8rBB = ByteBuffer.wrap(L8rToBytes);
			l8rBB.order(ByteOrder.LITTLE_ENDIAN);
			while (l8rBB.remaining()>8) {
				var b = Block.read(l8rBB);
				l8rBlocks.add(b);
				if (b.getBlockID() == BlockType.ChunksOffsets) {
					offsets = (TrackStreamingSections) b;
				}
			}
			l8rBB = null;
			L8rToBytes = null;
			if (offsets == null) {
				throw new Exception("Couldn't find block offsets in the region file !");
			}
		}
		
		//Block.doNotRead.put(BlockType.TPK, true);
		
		//we have the names of the models to replace, now it's time to iterate over the stream blocks and find the ones to edit
		
		FileInputStream fisStream = new FileInputStream(streamFileIn);
		FileOutputStream fosStream = new FileOutputStream(streamFileOut);
		
//		int totalAddedOffset = 0;
		long currentPositionIn = 0;
		long currentPositionOut = 0;
		
		System.out.println();
		if (offsets != null) for (var chunk : offsets) {
			
			if (currentPositionIn < chunk.FileOffset) { //if there was preexisting padding
				currentPositionIn += fisStream.skip(chunk.FileOffset - currentPositionIn);

				byte[] outBlock = Padding.makePadding(currentPositionOut, 2048);
				fosStream.write(outBlock);
				currentPositionOut += outBlock.length;
			}
			chunk.FileOffset = (int) currentPositionOut;

			System.out.print("\rEditing stream... "+(offsets.indexOf(chunk)*100/offsets.size())+"% - "+chunk.SectionName);

			if (blocksToEdit.contains(chunk.SectionName) 
//					|| "C132".equals(chunk.name)
					) { //need to edit this chunk
//			if (true) {
				
//				if (chunk.name.equals("Y2")) chunk = null;
				
//				System.out.println("Editing chunk "+chunk.name
//						+" at "+currentPositionIn+" in, length "+chunk.length1
//						);

				byte[] chunkBytes = new byte[chunk.CompressedSize];
				ByteArrayOutputStream outChunk = new ByteArrayOutputStream();
				fisStream.read(chunkBytes);
				currentPositionIn += chunk.CompressedSize;
				int posInChunk = 0;
				
				
//				boolean hasPadding = false;
//				int previousPaddingLength = 0;
				
				var bb = ByteBuffer.wrap(chunkBytes);
				bb.order(ByteOrder.LITTLE_ENDIAN);
				if (chunk.Size != chunk.CompressedSize) {
					byte[] partData = new byte[chunk.Size];
					var dataWriter = ByteBuffer.wrap(partData);
					dataWriter.order(ByteOrder.LITTLE_ENDIAN);

					//loops on the one or multiple compressed blocks (usually RefPack, 32768 bytes each)
					while (bb.hasRemaining()) {
						CompressedData d = (CompressedData) Block.read(bb);
						var decomp = Compression.decompress(d.data);
//						if (decomp==null) continue offsets;
						dataWriter.put(d.decompressionOffset, decomp);
					}
					
					dataWriter.position(0);
					bb = dataWriter;
				}
				
				
				while (bb.hasRemaining()) {
//					var blockStart = bb.position();
//					System.out.print("reading block at "+blockStart);

					//tried to keep old geoms intact but for some reason they need to be recompiled or the game crashes... sad, this fucks with LODs for some reason
//					if (binBlocksToReplace.get(Geometry.findBlockAndNameInGeomOrTPK(bb)) == null) {
//						Block.doNotRead.put(BlockType.Geometry, false);
//					} else {
//						Block.doNotRead.remove(BlockType.Geometry);
//					}
//					bb.position(blockStart);
					
					int chunkToInt;
					BlockType block = BlockType.get(chunkToInt = bb.getInt());
//					System.out.println("Next block %s, in %d, out %d".formatted(block.toString(), bb.position()-4, posInChunk));

					switch (block) { //custom method to prevent editing other read only blocks
					case Geometry:
					{
						Geometry g = new Geometry(bb);
//						System.out.println("Pumping Geometry %s".formatted(g.geomHeader.geomInfo.filename));
						byte[] outGeom;
						var replacementBlock = binBlocksToReplace.get(new Pair<>(g.geomHeader.geomInfo.blockname, g.geomHeader.geomInfo.filename));
						Geometry newGeom;
						if (replacementBlock != null && replacementBlock.getClass() == Geometry.class) {
							newGeom = (Geometry)replacementBlock;
							//use 1B_00 (fallback to 1A_00 if it doesn't exist) and 1Z_00 (no fallback), except XOs (keep everything)
							Part lodA = null, lodB = null;
							
							// copy over unknown data, maybe LOD-related
							for (var newPart : newGeom.parts) for (var oldPart : g.parts) if (newPart.header.binKey == oldPart.header.binKey) {
								newPart.header.Volume = oldPart.header.Volume;
								newPart.header.Density = oldPart.header.Density;
							}
							
							newGeom.geomHeader.geomInfo.blockname = g.geomHeader.geomInfo.blockname;
							if (newGeom.SAVE_autoReplaceWorldLODs && (chunk.SectionName.startsWith("X") || chunk.SectionName.startsWith("W") || chunk.SectionName.startsWith("U")) && !newGeom.geomHeader.geomInfo.filename.contains("XOs")) {
								for (var p : newGeom.parts) {
									if (p.name.endsWith("1A_00")) lodA = p;
									if (p.name.endsWith("1B_00")) lodB = p;
								}
								if (lodB != null && lodA != null) {
//									System.out.println("removing stuff");
									newGeom.parts.remove(lodA);
//									for (var p : newGeom.parts) System.out.println(p.name);
								}
							}
							outGeom = newGeom.save(posInChunk);
							if (newGeom.SAVE_autoReplaceWorldLODs && (chunk.SectionName.startsWith("X") || chunk.SectionName.startsWith("W") || chunk.SectionName.startsWith("U")) && !newGeom.geomHeader.geomInfo.filename.contains("XOs")) {
								if (lodB != null && lodA != null) newGeom.parts.add(0,lodA);
							}
						} else {
							outGeom = g.save(posInChunk);
						}
						outChunk.write(outGeom);
//						currentPositionOut += outGeom.length;
						posInChunk += outGeom.length;
						break;
					}
						
					case TPK:
					{
						TPK tpk = new TPK(bb);
//						System.out.println("Pumping TPK %s".formatted(tpk.header.info.filename));
						byte[] outTPK;

						var replacementBlock = binBlocksToReplace.get(new Pair<>(tpk.header.info.blockname.replace("STREAMINGTEXTUREPACK", ""), tpk.header.info.filename.split("\\.")[0].toUpperCase()));
						TPK newTPK;
						if (replacementBlock != null && replacementBlock.getClass() == TPK.class) {
							newTPK= (TPK)replacementBlock;
							newTPK.header.info.blockname = tpk.header.info.blockname;
							newTPK.header.info.filename = tpk.header.info.filename;
							
//							search: for (var t : tpk.textures) {
//								for (var rep : newTPK.textures) {
//									if (rep.binKey == t.binKey) continue search;
//								}
//								newTPK.textures.add(t); //add back old textures if not found -> DOESNT WORK
//							}

							outTPK = newTPK.save(posInChunk);
						} else {
							outTPK = tpk.save(posInChunk);
						}
							
						outChunk.write(outTPK);
//						currentPositionOut += outTPK.length;
						posInChunk += outTPK.length;
						break;
					}
					
					case Padding:
						//first padding block/unexpected padding
						{
							var length = bb.getInt();
							var blockStart = bb.position();
							bb.position(blockStart+length);
	
						}
						break;
						
//					case Padding:
//						{
//							var length = bb.getInt();
//							var blockStart = bb.position();
//							bb.position(blockStart+length);
//						}
////						byte[] padding = Padding.makePadding(posInChunk,2048); //game crashes when not set to 2048, collisions bug out if set to 2048
////						fosStream.write(padding);
////						currentPositionOut += padding.length;
////						posInChunk += padding.length;
//						break; //skip
						
					default:
						var b = new UnknownBlock(bb, chunkToInt);	
						byte[] outBlock = b.save(posInChunk);
						outChunk.write(outBlock);
//						currentPositionOut += outBlock.length;
						posInChunk += outBlock.length;
					}					
										
					//force padding between each block
					if (block != BlockType.Padding && bb.hasRemaining()) {
						if (bb.getInt(bb.position()) == 0) { //skip any padding block
							bb.getInt();
							var length = bb.getInt();
							var blockStart = bb.position();
							bb.position(blockStart+length);
							
							int paddingOffset = bb.position() % 256;
							
							byte[] padding = Padding.makePadding(posInChunk - paddingOffset, 256); //game crashes when not set to 2048, collisions bug out if set to 2048
							outChunk.write(padding);
//							currentPositionOut += padding.length;
							posInChunk += padding.length;
						}
					}

				}
				
				var outBytes = outChunk.toByteArray();
				if (chunk.Size != chunk.CompressedSize) {
					int off = 0;
					int compPos = 0;
					while (off < outBytes.length) {

						var decompressedLength = off + COMPRESSION_BLOCK_SIZE > outBytes.length ? outBytes.length - off : COMPRESSION_BLOCK_SIZE;
						var compressedData = Compression.compress(outBytes, off, 
								decompressedLength, 
								decompressedLength > 16 ? CompressionType.RefPack : CompressionType.RawDecompressed, 
								CompressionLevel.Medium);
						
						var compblock = new CompressedData(compressedData, decompressedLength, off, compPos).save((int) currentPositionOut);
						fosStream.write(compblock);
						currentPositionOut += compblock.length;
						
						off += COMPRESSION_BLOCK_SIZE;
						compPos += compblock.length;
					}
//					System.out.println("Compressing stream chunk %s!".formatted(chunk.name));
				} else {
					fosStream.write(outBytes);
					currentPositionOut += outBytes.length;
				}
				
				chunk.Size = outBytes.length;
				chunk.CompressedSize = (int) (currentPositionOut - chunk.FileOffset);
				
//				byte[] padding = Padding.makePadding(posInChunk,2048);
//				fosStream.write(padding);
//				currentPositionOut += padding.length;
//				posInChunk += padding.length;
				
			} else { //no need to edit this block, just pump and update offsets
				
//				System.out.println("Chunk "+chunk.name+" at "+currentPositionIn+ " length "+chunk.length1);
				var arr = new byte[chunk.CompressedSize];
				if (fisStream.read(arr) < chunk.CompressedSize) {
					System.out.println("something went wrong at "+currentPositionIn+" in chunk "+chunk.SectionName);
					chunk = null;
				}
				assert(chunk != null); //remove compiler whining for a willingly executed crash
				currentPositionIn += chunk.CompressedSize;
				fosStream.write(arr); 
				fosStream.flush();
				currentPositionOut += chunk.CompressedSize;
				arr = null;
				
			}
			fosStream.flush();
			
		} else { //working on a single file without chunk offsets
			
			
			byte[] chunkBytes = new byte[fisStream.available()];
			fisStream.read(chunkBytes);
			int posInChunk = 0;
			
			var bb = ByteBuffer.wrap(chunkBytes);
			bb.order(ByteOrder.LITTLE_ENDIAN);
			while (bb.hasRemaining()) {
//				var blockStart = bb.position();
//				System.out.print("reading block at "+blockStart);

//				Block.doNotRead.put(BlockType.Padding, false);
				Block b = Block.read(bb);
				
//				System.out.println(", ID="+(b.getBlockID() == BlockType.INVALID ? String.format("0x%08X", ((UnknownBlock)b).ID) : b.getBlockID())+", end at "+bb.position()+", length "+(bb.position()-blockStart));
				if (b.getClass() == Geometry.class) { // check the need to replace the geometry
					Geometry g = (Geometry) b;
					byte[] outGeom;
					if (binBlocksToReplace.get(new Pair<>(g.geomHeader.geomInfo.blockname, g.geomHeader.geomInfo.filename)) != null) {
						outGeom = binBlocksToReplace.get(new Pair<>(g.geomHeader.geomInfo.blockname, g.geomHeader.geomInfo.filename)).save(posInChunk);
						System.out.println("Replacing Geometry %s".formatted(g.geomHeader.geomInfo.filename));
					} else {
						outGeom = g.save(posInChunk);
						System.out.println("Keeping Geometry %s".formatted(g.geomHeader.geomInfo.filename));
					}
					fosStream.write(outGeom);
					currentPositionOut += outGeom.length;
					posInChunk += outGeom.length;
				} else if (b.getClass() == TPK.class) {
					TPK tpk = (TPK) b;
					byte[] outTPK;

					var replacementBlock = binBlocksToReplace.get(new Pair<>(tpk.header.info.blockname.replace("STREAMINGTEXTUREPACK", ""), tpk.header.info.filename.split("\\.")[0].toUpperCase()));
					TPK newTPK;
					if (replacementBlock != null && replacementBlock.getClass() == TPK.class) {
						newTPK= (TPK)replacementBlock;
						newTPK.header.info.blockname = tpk.header.info.blockname;
						newTPK.header.info.filename = tpk.header.info.filename;

						outTPK = newTPK.save(posInChunk);
						System.out.println("Replacing TPK %s".formatted(tpk.header.info.filename));
					} else {
						outTPK = tpk.save(posInChunk);
						System.out.println("Keeping TPK %s".formatted(tpk.header.info.filename));
					}
						
					fosStream.write(outTPK);
					currentPositionOut += outTPK.length;
					posInChunk += outTPK.length;
					
				} else if (b.getClass() == Padding.class){
					// do nothing, TODO padding is still not it (or is it geometry ???)
				} else {
					byte[] outBlock = b.save(posInChunk);
					fosStream.write(outBlock);
					currentPositionOut += outBlock.length;
					posInChunk += outBlock.length;
				}

				// make padding after each block read
				if (b.getClass() != Padding.class && bb.hasRemaining()) {
					byte[] padding = Padding.makePadding(posInChunk,128);
					fosStream.write(padding);
					currentPositionOut += padding.length;
					posInChunk += padding.length;
				}
			}
		} //working on a single file without chunk offsets
		
		fisStream.close();
		fosStream.close();

		System.out.println(); //fix last line
		
		if (l8rFile != null && l8rBlocks != null) {
			FileOutputStream fosL8r = new FileOutputStream(regionFileOut);
			for (var b : l8rBlocks) {
				fosL8r.write(b.save(0));
			}
			fosL8r.close();
		}
//		System.out.println();
		Block.doNotRead.clear();
	}

	public static void checkForGeomConflict(HashMap<Pair<String, String>, Block> binBlocksToReplace, String s, Geometry g) {
		var pair = new Pair<>(g.geomHeader.geomInfo.blockname, g.geomHeader.geomInfo.filename);
		if (binBlocksToReplace.containsKey(pair)) {
			System.out.println("CONFLICT DETECTED: %s - %s already existing, found in %s".formatted(g.geomHeader.geomInfo.blockname, g.geomHeader.geomInfo.filename, s));
			var existing = (Geometry)binBlocksToReplace.get(pair);
			newparts: for (var np : g.parts) {
				for (var p : existing.parts) {
					if (p.header.binKey == np.header.binKey) {
						System.out.println("CONFLICT RESOLUTION: Duplicate part %s, keeping previous.".formatted(p.name));
						break newparts;
					}
				}
				System.out.println("CONFLICT RESOLUTION: Adding part %s.".formatted(np.name));
				existing.parts.add(np);
			}
		} else
			binBlocksToReplace.put(
					pair,
					g
					);
	}
	public static void checkForTPKConflict(HashMap<Pair<String, String>, Block> binBlocksToReplace, String s, TPK tpk) {
		var pair = new Pair<>(tpk.header.info.blockname.replace("STREAMINGTEXTUREPACK", ""), tpk.header.info.filename.split("\\.")[0].toUpperCase()); //getting around binary's xml
		if (binBlocksToReplace.containsKey(pair)) {
			System.out.println("CONFLICT DETECTED: %s - %s already existing, found in %s".formatted(tpk.header.info.blockname, tpk.header.info.filename, s));
			var existing = (TPK)binBlocksToReplace.get(pair);
			newparts: for (var nt : tpk.textures) {
				for (var t : existing.textures) {
					if (t.binKey == nt.binKey) {
						System.out.println("CONFLICT RESOLUTION: Duplicate texture %s, keeping highest resolution.".formatted(t.name));
						if (nt.width >= t.width && nt.height >= t.height) {
							existing.textures.set(existing.textures.indexOf(t), nt);
						}
						break newparts;
					}
				}
				System.out.println("CONFLICT RESOLUTION: Adding texture %s.".formatted(nt.name));
				existing.textures.add(nt);
			}
		} else
			binBlocksToReplace.put(
					pair,
					tpk);
	}

	public ArrayList<Pair<String,String>> readConfig(File f) throws IOException{
		return readConfig(f, null);
	}
	public ArrayList<Pair<String,String>> readConfig(File f, File masterConfig) throws IOException {
		if (new File(Versions.geomDefaultConfig).isFile()) { //read base settings
			var br = new BufferedReader(new FileReader(new File(Versions.geomDefaultConfig)));
			String l;
			int lineNbr=0;
			while ((l=br.readLine())!=null) {
				lineNbr++;
				readConfigLine(l, lineNbr);
			}//loop on config file lines
			br.close();
		}
		
		if (masterConfig != null && masterConfig.isFile()) { //read base settings
			var br = new BufferedReader(new FileReader(masterConfig));
			String l;
			int lineNbr=0;
			while ((l=br.readLine())!=null) {
				lineNbr++;
				readConfigLine(l, lineNbr);
			}//loop on config file lines
			br.close();
		}
		
		var settings = new ArrayList<Pair<String,String>>();
		var br = new BufferedReader(new FileReader(f));
		String l;
		int lineNbr=0;
		while ((l=br.readLine())!=null) {
			lineNbr++;
			readConfigLine(l, lineNbr, settings);
		}//loop on config file lines
		br.close();
		
		
		if (new File(Versions.geomDefaultConfig).isFile()) { //read override settings
			br = new BufferedReader(new FileReader(new File(Versions.geomDefaultConfig)));
			lineNbr=0;
			while ((l=br.readLine())!=null) if (l.contains("override")) {
				lineNbr++;
				readConfigLine(l, lineNbr);
			}//loop on config file lines
			br.close();
		}

		if (masterConfig != null && masterConfig.isFile()) { //read override settings
			br = new BufferedReader(new FileReader(masterConfig));
			lineNbr=0;
			while ((l=br.readLine())!=null) if (l.contains("override")) {
				lineNbr++;
				readConfigLine(l, lineNbr);
			}//loop on config file lines
			br.close();
		}

		
		return settings;
	}

	public static final String[] ALL_VALID_CONFIG_SETTINGS = {
			 "UseMultithreading",
			 "CompressionType",
			 "CompressionLevel",
			 "CarName",
			 "FileName",
			 "BlockName",
			 "RemoveUselessAutosculpt",
			 "OptimizeMaterials",
			 "VertexColors",
			 "Tangents",
			 "FlipV",
			 "ForceAsFix",
			 "FixAutosculptNormals",
			 "SortAllByName",
			 "CopyMissingLODs",
			 "CopyLodD",
			 "CopyLastLod",
			 "UseOffsetsTable",
			 "AutoReplaceWorldLODs",
			 "RemoveInvalid",
			 "ProtectModel",
			 "CheckModel",
			 "MakeDataBlock",
			 "VertexColorBrightnessMin",
			 "VertexColorBrightnessMax",
			 "VertexColorBrightnessFactor",
			 "VertexColorBrightnessNormalOffset",
			 "VertexColorBrightnessMinWheel",
			 "VertexColorBrightnessMaxWheel",
			 "VertexColorBrightnessFactorWheel",
			 "VertexColorBrightnessNormalOffsetWheel",
			 "Platform"
	};
	
	public boolean readConfigLine(String l, int lineNbr) {
		return readConfigLine(l, lineNbr, null);
	}
	public boolean readConfigLine(String l, int lineNbr, ArrayList<Pair<String,String>> settings) {
		try {
			int iterator;
			switch (l.split("	")[0].split(" ")[0]) { // support for both space and tab separators
			case "SETTING": {
				for (var s1 : l.split("	")) for (var s2 : s1.split(" ")) if (s2.contains("=")) {
					var setting = s2.split("=")[0];
					var value = s2.split("=")[1];
					if (settings != null) settings.add(new Pair<>(setting, value));
					if (SAVE_makeDataBlock) this.geomHeader.geomData.datas.put("SETTING",s2);
					return setSetting(setting, value);
				}
				break;}

			case "RENAME":
				iterator = 0;
				String toren = null;
				for (var s1 : l.split("	")) for (var s2 : s1.split(" ")) if (!s2.isEmpty()) {
					switch(iterator) {
					case 1:
						toren = s2;
						break;
					case 2:
						renameParts.add(new Pair<>(toren, s2));
						break;
					}
					iterator++;
				}
				break;

			case "COPY":
				ArrayList<String> toCopy = new ArrayList<>();
				for (var s1 : l.split("	")) for (var s2 : s1.split(" ")) if (!s2.isEmpty() && !s2.equals("COPY")) {
					toCopy.add(s2);
				}
				if (toCopy.size()>1) copyParts.add(toCopy);
				break;
				
			case "DELETE":
				iterator = 0;
				for (var s1 : l.split("	")) for (var s2 : s1.split(" ")) if (!s2.isEmpty()) {
					switch(iterator) {
					case 1:
						deleteParts.add(s2);
						break;
					}
					iterator++;
				}
				break;
				
			case "MATERIAL": // IF THE CAR NAME ISN'T SET BEFORE THIS, CAR-SPECIFIC TEXTURES WILL BREAK
				var m = new Material(this, l);
				materials.add(m);
				break;
				
			case "MARKER":
				var mp = new MPoint();
				iterator = 0;
				float u=0, v=0, w=0; //euler angles
				for (var s1 : l.split("	")) for (var s2 : s1.split(" ")) if (!s2.isEmpty() && !s2.equals("MARKER")) {
					switch (iterator) {
					case 0:
						mp.uniqueName = s2;
						break;
					case 1:
						mp.nameHash = Hash.findBIN(s2);
						break;
					case 2:
						mp.tempPartName = s2;
						break;
					case 3:
						u = Float.parseFloat(s2);
						break;
					case 4:
						v = Float.parseFloat(s2);
						break;
					case 5:
						w = Float.parseFloat(s2);
						break;
					case 6:
						mp.scaleX = Float.parseFloat(s2);
						break;
					case 7:
						mp.scaleY = Float.parseFloat(s2);
						break;
					case 8:
						mp.scaleZ = Float.parseFloat(s2);
						break;
					}
					iterator++;
				}
				if (iterator ==7) {
					mp.scaleY = mp.scaleX;
					mp.scaleZ = mp.scaleX;
				}
				mp.matrix = mp.eulerAnglesToMatrix(u, v, w);

				if (!mpointsAll.contains(mp)) {
					mpointsAll.add(mp);
					mp.tempPartNames.add(mp.tempPartName);
				} else {
					mpointsAll.get(mpointsAll.indexOf(mp)).tempPartNames.add(mp.tempPartName);
				}
//				if (!mpointsAll.contains(mp)) {
//					mpointsPositions.add(new MPointPositionCube(mp));
//
////					mp.tempPartNames.add(mp.tempPartName);
//				}
//				else {
////					mpoints.get(mpoints.indexOf(mp)).tempPartNames.add(mp.tempPartName);
//					mpointsPositions.get(mpointsPositions.indexOf(mp)).mpoints.add(mp);
////					System.out.println("should be working "+mp.uniqueName+" partname "+mp.tempPartName);
//				}
				
				
//				System.out.println("Marker : "+l);
				break;
				
			case "ASLINK":
				var asl = new AutosculptLinking();
				for (var s1 : l.split("	")) for (var s2 : s1.split(" ")) if (!s2.isEmpty() && !s2.equals("ASLINK")) {
					if (!s2.contains(",")) { //part name
						asl.tempPartName = s2;
					} else {
						asl.links.add(new AutosculptLink(Hash.findBIN(carname+"_"+s2.split(",")[0]), 
								Short.parseShort(s2.split(",")[1]), 
								Short.parseShort(s2.split(",")[2]), 
								Short.parseShort(s2.split(",")[3]), 
								Short.parseShort(s2.split(",")[4])  ));
					}
				}
				AutosculptLinking existingLink = null;
				for (var link : asLinking) {
					if (link.tempPartName.equals(asl.tempPartName)) {
						existingLink = link;
						break;
					}
				}
				if (existingLink == null) asLinking.add(asl);
				else {
					for (var lk : asl.links) existingLink.links.add(lk); //merge duplicates
				}
//				System.out.println("Autosculpt link : "+l);
				break;
				
			case "PRIORITY":
				System.out.println("WARNING: PRIORITY is a deprecated feature, please set texture priority directly in materials.");
				var prio = new RenderPriority();
				priorities.add(prio);
				for (var s1 : l.split("	")) for (var s2 : s1.split(" ")) if (!s2.isEmpty() && !s2.equals("PRIORITY")) {
					if (!s2.contains("=")) { //part name
						prio.partName = s2;
					} else {
						Material material = null;
						for (var mat : materials) if (mat.uniqueName.equals(s2.split("=")[0])) {
							material = mat;
							break;
						}
						if (material != null) prio.values.add(new Pair<>(material, Integer.parseInt(s2.split("=")[1])));
					}
				}
				break;
				
			case "SHADERUSAGE": //define a custom shader usage in the config
				if (SAVE_makeDataBlock) this.geomHeader.geomData.datas.put("SHADERUSAGE",l.substring(12));
//				if (!ShaderUsage.isLoaded) ShaderUsage.updateUsages();
				Shader.parseUsage(l.substring(12));
				break;
			}
			return true;
		} catch (Exception e) {
			System.out.println("WARNING : Error reading configuration file, line "+lineNbr+". Trying to compile nonetheless.");
			System.out.println("> "+l);
			e.printStackTrace();
		}
		return false;
	}

	public boolean setSetting(String setting, String value) {
		switch (setting) {
		case "UseMultithreading":
			USE_MULTITHREADING = Boolean.parseBoolean(value);
//			if (USE_MULTITHREADING) System.out.println("Now using multi-threading");
//			else System.out.println("Now using single-threading");
			break;
			
		case "UseOffsetsTable":
			SAVE_useOffsetsTable = Boolean.parseBoolean(value);
//			if (SAVE_useOffsetsTable) System.out.println("Using an offsets table");
//			else System.out.println("Not using any offsets table");
			break;
			
		case "CompressionType":
			defaultCompressionType = CompressionType.get(value);
//			System.out.println("Compression type set : "+defaultCompressionType.getName());
			break;
		case "CompressionLevel":
			defaultCompressionLevel = CompressionLevel.fromName(value);
//			System.out.println("Compression level set : "+defaultCompressionLevel.getName());
			break;
		case "CarName":
			carname = value;
//			System.out.println("Car name set : "+carname);
			break;
			
		case "FileName":
			String fileName = value;
			if (fileName.length() > 52) fileName = fileName.substring(0, 51);
//			System.out.println("File name set : "+fileName);
			geomHeader.geomInfo.filename = fileName;
			break;
		case "BlockName":
			String blockName = value;
			if (blockName.length() > 36) blockName = blockName.substring(0, 35);
//			System.out.println("Block name set : "+blockName);
			geomHeader.geomInfo.blockname = blockName;
			break;
			
			//SAVING SETTINGS
		case "RemoveUselessAutosculpt":
			SAVE_removeUselessAutosculptParts = Boolean.parseBoolean(value);
//			if (SAVE_removeUselessAutosculptParts) System.out.println("Removing useless T0 Autosculpt parts (lighter file)");
			break;
		case "OptimizeMaterials":
			SAVE_optimizeMaterials = Boolean.parseBoolean(value);
//			if (SAVE_optimizeMaterials) System.out.println("Optimizing materials to (slightly) reduce file size");
			break;
			
			//IMPORTING SETTINGS
		case "VertexColors":
			IMPORT_importVertexColors = false;
			IMPORT_calculateVertexColors = false;
			if (value.equals("Import")) {
				IMPORT_importVertexColors = true;
//				System.out.println("Importing vertex colors");
			}
			else if (value.equals("Calculate") || value.equals("Generate")) {
				IMPORT_calculateVertexColors = true;
//				System.out.println("Generating vertex colors");
			} //else System.out.println("Not using vertex colors (lighter file, poor shadows)");
			break;
		case "Tangents":
			IMPORT_Tangents = SettingsImport_Tangents.get(value);
//			System.out.println("Tangents behavior : "+IMPORT_Tangents.getName() +" ("+ IMPORT_Tangents.getDesc()+")");
			break;
		case "FlipV":
			IMPORT_flipV = Boolean.parseBoolean(value);
//			if (IMPORT_flipV) System.out.println("Flipping V texture coordinates.");
			break;
			
			//EXPERIMENTAL SETTINGS
		case "ForceAsFix":
			forceAsFixOnParts.add(value);
//			System.out.println("Forcing Autosculpt fix : "+value);
			break;
		case "FixAutosculptNormals":
			SAVE_fixAutosculptNormals = Boolean.parseBoolean(value);
//			if (SAVE_fixAutosculptNormals) System.out.println("Attempting to fix normals on Autosculpt zero area triangles.");
			break;
			
		case "SortAllByName":
			SAVE_sortEverythingByName = Boolean.parseBoolean(value);
//			if (SAVE_sortEverythingByName) System.out.println("Sorting everything by name.");
			break;
			
		case "CopyMissingLODs":
			SAVE_copyMissingLODs = Boolean.parseBoolean(value);
//			if (SAVE_copyMissingLODs) System.out.println("Copying missing LODs.");
			break;
		case "MakeLodD":
		case "CopyLodD":
		case "CopyLastLod":
			SAVE_copyLOD_D = Boolean.parseBoolean(value);
//			if (SAVE_copyLOD_D) System.out.println("Copying parts to the lowest lod. This shouldn't be used.");
			break;

		case "AutoReplaceWorldLODs":
			SAVE_autoReplaceWorldLODs = Boolean.parseBoolean(value);
//			if (SAVE_autoReplaceWorldLODs) System.out.println("Automatically replacing other world model LODs.");
			break;
			
		case "RemoveInvalid":
			SAVE_removeInvalid = Boolean.parseBoolean(value);
//			if (SAVE_removeInvalid) System.out.println("Removing invalid parts.");
			break;
		case "ProtectModel":
			SAVE_protectModel = Boolean.parseBoolean(value);
//			if (SAVE_protectModel) System.out.println("Protecting model to prevent easy editing.");
			break;
		case "CheckModel":
			SAVE_checkModel = Boolean.parseBoolean(value);
//			if (SAVE_checkModel) System.out.println("Checking model and displaying potential issues.");
			break;
			
		case "MakeDataBlock":
			SAVE_makeDataBlock = Boolean.parseBoolean(value);
			if (SAVE_makeDataBlock) {
//				System.out.println("Adding an UCGT metadata block.");
				geomHeader.geomData = new UCGTData();
				geomHeader.subBlocks.add(geomHeader.geomData);
			}
			break;

		case "VertexColorBrightnessMin":
			VertexColorBrightnessMin = Integer.parseInt(value);
			break;
		case "VertexColorBrightnessMax":
			VertexColorBrightnessMax = Integer.parseInt(value);
			break;
		case "VertexColorBrightnessFactor":
			VertexColorBrightnessFactor = Integer.parseInt(value);
			break;
		case "VertexColorBrightnessNormalOffset":
			VertexColorBrightnessNormalOffset = Float.parseFloat(value);
			break;

		case "VertexColorBrightnessMinWheel":
			VertexColorBrightnessMinWheel = Integer.parseInt(value);
			break;
		case "VertexColorBrightnessMaxWheel":
			VertexColorBrightnessMaxWheel = Integer.parseInt(value);
			break;
		case "VertexColorBrightnessFactorWheel":
			VertexColorBrightnessFactorWheel = Integer.parseInt(value);
			break;
		case "VertexColorBrightnessNormalOffsetWheel":
			VertexColorBrightnessNormalOffsetWheel = Float.parseFloat(value);
			break;
			
		case "Platform":
			platform = Platform.get(value);
//			System.out.println("Using "+platform.getName()+" platform.");
			this.changePlatform(platform);
			switch (platform) {
			case PC:
				break;
			case X360:
				System.out.println("X360 support is experimental!");
				break;
			case Prostreet_PC:
			case Prostreet_X360:
				System.out.println("ProStreet support is experimental!");
				break;
			case PS3:
			case Carbon_PC:
				System.out.println("Compiling not supported!");
			}
			break;
			
		default:
			System.out.println("Setting not supported : "+setting);
			return false;
		}
		return true;
	}
	
	public Object getSetting(String setting) {
		switch (setting) {
		case "UseMultithreading":
			return USE_MULTITHREADING;
		case "UseOffsetsTable":
			return SAVE_useOffsetsTable;
			
		case "CompressionType":
			return defaultCompressionType;
		case "CompressionLevel":
			return defaultCompressionLevel;
		case "CarName":
			return carname;
			
		case "FileName":
			return geomHeader.geomInfo.filename;
		case "BlockName":
			return geomHeader.geomInfo.blockname;
			
			//SAVING SETTINGS
		case "RemoveUselessAutosculpt":
			return SAVE_removeUselessAutosculptParts;
		case "OptimizeMaterials":
			return SAVE_optimizeMaterials;
			
			//IMPORTING SETTINGS
		case "VertexColors":
			if (IMPORT_importVertexColors) return "Import";
			if (IMPORT_calculateVertexColors) return "Calculate";
			return "None";
		case "Tangents":
			return IMPORT_Tangents;
		case "FlipV":
			return IMPORT_flipV;
			
			//EXPERIMENTAL SETTINGS
		case "ForceAsFix":
			return forceAsFixOnParts;
		case "FixAutosculptNormals":
			return SAVE_fixAutosculptNormals;
			
		case "SortAllByName":
			return SAVE_sortEverythingByName;
			
		case "CopyMissingLODs":
			return SAVE_copyMissingLODs;
		case "MakeLodD":
		case "CopyLodD":
		case "CopyLastLod":
			return SAVE_copyLOD_D;

		case "AutoReplaceWorldLODs":
			return SAVE_autoReplaceWorldLODs;
			
		case "RemoveInvalid":
			return SAVE_removeInvalid;
		case "ProtectModel":
			return SAVE_protectModel;
		case "CheckModel":
			return SAVE_checkModel;
			
		case "MakeDataBlock":
			return SAVE_makeDataBlock;
		case "VertexColorBrightnessMin":
			return VertexColorBrightnessMin;
		case "VertexColorBrightnessMax":
			return VertexColorBrightnessMax;
		case "VertexColorBrightnessFactor":
			return VertexColorBrightnessFactor;
		case "VertexColorBrightnessNormalOffset":
			return VertexColorBrightnessNormalOffset;

		case "VertexColorBrightnessMinWheel":
			return VertexColorBrightnessMinWheel;
		case "VertexColorBrightnessMaxWheel":
			return VertexColorBrightnessMaxWheel;
		case "VertexColorBrightnessFactorWheel":
			return VertexColorBrightnessFactorWheel;
		case "VertexColorBrightnessNormalOffsetWheel":
			return VertexColorBrightnessNormalOffsetWheel;
			
		case "Platform":
			return platform;
		default:
			System.out.println("Setting not supported : "+setting);
			return null;
		}
	}

	public static void writeDefaultConfig() throws IOException {
		writeDefaultConfig(new File(Versions.geomDefaultConfig));
	}
	public static void writeDefaultConfig(File f) throws IOException {
		new File(f.getParent()).mkdirs();
		var bw = new BufferedWriter(new FileWriter(f));
		
		bw.write("=== DEFAULT CONFIGURATION FILE  ===\n");
		bw.write("UCGT v%s by needeka\n".formatted(Versions.geom_version));
		bw.write("Flags usage: \n"
				+ " - \"always\" to always include in generated configs\n"
				+ " - \"nondefault\" to include in generated configs if different from the value given in this file\n"
				+ " - \"override\" to override any corresponding setting given in the model-specific config upon compiling\n");
		bw.write("\n--- Settings ---\n");
				
		bw.write("SETTING	Platform="+Platform.PC.getName()+"	nondefault\n");
		bw.write("SETTING	UseMultithreading="+USE_MULTITHREADING+"	always\n");
		bw.write("SETTING	CompressionType="+CompressionType.RawDecompressed+"	always\n");
		bw.write("SETTING	CompressionLevel="+CompressionLevel.High.getName()+"	always\n");

		bw.write("SETTING	UseOffsetsTable=true	nondefault\n");
		bw.write("SETTING	VertexColors=Import	always\n");
		bw.write("SETTING	Tangents=High	always\n");
		bw.write("SETTING	FlipV=false\n");
		
		bw.write("SETTING	SortAllByName=true\n");
		bw.write("SETTING	RemoveInvalid=true	always\n");
		bw.write("SETTING	RemoveUselessAutosculpt=true	always\n");
		bw.write("SETTING	OptimizeMaterials=true	always\n");
		
		bw.write("SETTING	CopyMissingLODs=false	always\n");
		bw.write("SETTING	CopyLastLod=false	always\n");
		bw.write("SETTING	AutoReplaceWorldLODs=true\n");
		
		bw.write("SETTING	FixAutosculptNormals=true	always\n");
		bw.write("SETTING	CheckModel=true	always\n");
		
		bw.write("SETTING	FileName=GEOMETRY.BIN	nondefault\n");
		bw.write("SETTING	BlockName=DEFAULT	nondefault\n");

		bw.write("SETTING	ProtectModel=false\n");
		bw.write("SETTING	MakeDataBlock=false\n");
		
		bw.write("SETTING	VertexColorBrightnessMin=0\n");
		bw.write("SETTING	VertexColorBrightnessMax=255\n");
		bw.write("SETTING	VertexColorBrightnessFactor=150\n");
		bw.write("SETTING	VertexColorBrightnessNormalOffset=0.8\n");
		bw.write("SETTING	VertexColorBrightnessMinWheel=20\n");
		bw.write("SETTING	VertexColorBrightnessMaxWheel=255\n");
		bw.write("SETTING	VertexColorBrightnessFactorWheel=150\n");
		bw.write("SETTING	VertexColorBrightnessNormalOffsetWheel=0.8\n");
		
		bw.close();
	}
	
	public static void ctkConfigToUCGTConfig(File ctkConfig, File config) throws IOException{
		ctkConfigToUCGTConfig(ctkConfig,config,"MISSING");
	}
	public static void ctkConfigToUCGTConfig(File ctkConfig, File config, String carname) throws IOException {
		var br = new BufferedReader(new FileReader(ctkConfig));

		String l;
		Platform plat = Platform.PC;
		while ((l=br.readLine())!=null) {
			if (l.startsWith("MATERIAL") && l.contains("UC_PAINT")) {
				plat = Platform.PC;
				break;
			}
			if (l.startsWith("MATERIAL") && l.contains("PS_PAINT")) {
				plat = Platform.Prostreet_PC;
				break;
			}
		}
		br.close();
		
		
		br = new BufferedReader(new FileReader(ctkConfig));
		
		var bw = new BufferedWriter(new FileWriter(config));
		
		bw.write("=== CONFIGURATION FILE ===\n"
				+ "UCGT v"+Versions.geom_version+" by needeka\n"
				+ "Converted from a CTK model - please fill in what's missing and check what's already filled in !\n"
				+ "\n--- Settings ---\n");
		bw.write("SETTING	CarName="+carname+"\n"
				+ "SETTING	UseMultithreading=true\n"
				+ "SETTING	CompressionType=RawDecompressed\n"
				+ "SETTING	CompressionLevel=Maximum\n"
				+ "SETTING	VertexColors=Calculate\n"
				+ "SETTING	Tangents=High\n"
				+ "SETTING	FlipV=true\n"
				+ "SETTING	RemoveUselessAutosculpt=true\n"
				+ "SETTING	OptimizeMaterials=false\n"
				+ "SETTING	FixAutosculptNormals=true\n"
				+ "SETTING	RemoveInvalid=true\n"
				+ "SETTING	CopyMissingLODs=false\n"
				+ "SETTING	CheckModel=true\n"
				+ (plat != Platform.PC ? "SETTING	Platform="+plat.getName()+"\n" : "")
				+ "\n--- Converted data from CTK config ---\n" );
		
		int iterator;
		while ((l=br.readLine())!=null) {
			switch (l.split("	")[0].split(" ")[0]) { // support for both space and tab separators
				
			case "PART":
				iterator = 0;
				String meshName = "";
				String wantedPart = "";
				for (var s1 : l.split("	")) for (var s2 : s1.split(" ")) if (!s2.isEmpty()) {
					switch(iterator) {
					case 2:
						//mesh in the model
						meshName = s2;
						break;
					case 3:
						//wanted part name
						wantedPart = s2;
						break;
					}
					iterator++;
				}
				if (!meshName.equals(wantedPart)) {
					bw.write("RENAME	"+meshName+"	"+wantedPart+"\n");
				}
				break;
			
			case "MATERIAL":
				iterator = 0;
				Shader usage = Shader.get("Diffuse");
				String mat = "MISSING";
				String shader = "UC_PAINT";
				String diffuse = null;
				String normalmap = null;

				String selfillumination = null;
				String ambient = null;
				for (var s1 : l.split("	")) for (var s2 : s1.split(" ")) if (!s2.isEmpty()) {
					switch(iterator) {
					case 2:
						//material name
						mat = s2;
						break;
					case 3:
						//material shader
						shader = s2;
						break;
					case 4:
						//material texture
						diffuse = s2;
						break;
					case 5:
						//material normalmap
						normalmap = s2;
						break;
					}
					iterator++;
				}
				
				if (shader.startsWith("UC_")) {
					//hardcoded CTK fake shaders
					switch(shader) {
					case "UC_BADGING_UNIVERSAL":
						usage = Shader.get("DiffuseAlpha");
						shader = "DECAL";
						diffuse = "BADGING_UNIVERSAL";
						break;
					case "UC_BRAKELIGHT":
						usage = Shader.get("DiffuseGlow");
						shader = "BRAKELIGHT";
						diffuse = "%_KIT00_BRAKELIGHT_OFF";
						selfillumination = "%_KIT00_BRAKELIGHT_ON";
						break;
					case "UC_BRAKELIGHTGLASS":
						usage = Shader.get("DiffuseGlowAlpha");
						shader = "BRAKELIGHTGLASS";
						diffuse = "%_KIT00_BRAKELIGHT_GLASS_OFF";
						selfillumination = "%_KIT00_BRAKELIGHT_GLASS_ON";
						break;
					case "UC_BRAKELIGHTGLASSRED":
						usage = Shader.get("DiffuseGlowAlpha");
						shader = "BRAKELIGHTGLASSRED";
						diffuse = "%_KIT00_BRAKELIGHT_GLASS_OFF";
						selfillumination = "%_KIT00_BRAKELIGHT_GLASS_ON";
						break;
					case "UC_DECAL":
						usage = Shader.get("DiffuseNormalAlpha");
						shader = "DECAL";
						diffuse = "%_BADGING";
						normalmap = "%_BADGING_N";
						break;
					case "UC_DEFROSTER":
						usage = Shader.get("DiffuseAlpha");
						shader = "DEFROSTER";
						diffuse = "REAR_DEFROSTER";
						break;			
					case "UC_HEADLIGHTGLASS":
						usage = Shader.get("DiffuseAlpha");
						shader = "HEADLIGHTGLASS";
						diffuse = "%_KIT00_HEADLIGHT_GLASS_ON";
						break;		
					case "UC_PAINT":
						usage = Shader.get("DiffuseNormalSwatch");
						shader = "CARSKIN";
						if ("METAL_SWATCH".equals(diffuse)) ambient = "METAL_SWATCH"; else ambient = "%_SKIN1";
						diffuse = "CARBONFIBRE_PLACEHOLDER";
						normalmap = "DAMAGE_N";
						break;
					case "UC_WHEEL":
						usage = Shader.get("Diffuse");
						shader = "MAGSILVER";
						diffuse = "%_WHEEL";
						break;
					case "UC_WHEEL_RUBBER":
						usage = Shader.get("DiffuseNormalAlpha");
						shader = "RUBBER";
						diffuse = "TIRE_STYLE01";
						normalmap = "TIRE_STYLE01_N";
						break;
					case "UC_WINDOW_FRONT":
						usage = Shader.get("DiffuseAlpha");
						shader = "WINDSHIELD";
						diffuse = "WINDOW_FRONT";
						ambient = "%_SKIN1";
						break;
					case "UC_WINDOW_LEFT_FRONT":
						usage = Shader.get("DiffuseAlpha");
						shader = "WINDSHIELD";
						diffuse = "WINDOW_LEFT_FRONT";
						ambient = "%_SKIN1";
						break;
					case "UC_WINDOW_RIGHT_FRONT":
						usage = Shader.get("DiffuseAlpha");
						shader = "WINDSHIELD";
						diffuse = "WINDOW_RIGHT_FRONT";
						ambient = "%_SKIN1";
						break;
					case "UC_WINDOW_REAR":
						usage = Shader.get("DiffuseAlpha");
						shader = "WINDSHIELD";
						diffuse = "WINDOW_REAR";
						ambient = "%_SKIN1";
						break;
					case "UC_WINDOW_LEFT_REAR":
						usage = Shader.get("DiffuseAlpha");
						shader = "WINDSHIELD";
						diffuse = "WINDOW_LEFT_REAR";
						ambient = "%_SKIN1";
						break;
					case "UC_WINDOW_RIGHT_REAR":
						usage = Shader.get("DiffuseAlpha");
						shader = "WINDSHIELD";
						diffuse = "WINDOW_RIGHT_REAR";
						ambient = "%_SKIN1";
						break;
					}
				} else if (shader.startsWith("PS_")) {
					switch(shader) {
					case "PS_PAINT":
						usage = Shader.findLegacyUsage("DiffuseNormalSwatchAlpha", Platform.Prostreet_PC);
						shader = "CARSKIN";
						if ("METAL_SWATCH".equals(diffuse)) ambient = "METAL_SWATCH"; else ambient = "%_SKIN1";
						diffuse = "CARBONFIBRE_PLACEHOLDER";
						normalmap = "DAMAGE_N";
						break;
					case "PS_WINDOW_FRONT":
						usage = Shader.findLegacyUsage("DiffuseSwatchAlpha", Platform.Prostreet_PC);
						shader = "WINDSHIELD";
						diffuse = "WINDOW_FRONT";
						ambient = "%_SKIN1";
						break;
					case "PS_WINDOW_LEFT_FRONT":
						usage = Shader.findLegacyUsage("DiffuseSwatchAlpha", Platform.Prostreet_PC);
						shader = "WINDSHIELD";
						diffuse = "WINDOW_LEFT_FRONT";
						ambient = "%_SKIN1";
						break;
					case "PS_WINDOW_RIGHT_FRONT":
						usage = Shader.findLegacyUsage("DiffuseSwatchAlpha", Platform.Prostreet_PC);
						shader = "WINDSHIELD";
						diffuse = "WINDOW_RIGHT_FRONT";
						ambient = "%_SKIN1";
						break;
					case "PS_WINDOW_REAR":
						usage = Shader.findLegacyUsage("DiffuseSwatchAlpha", Platform.Prostreet_PC);
						shader = "WINDSHIELD";
						diffuse = "WINDOW_REAR";
						ambient = "%_SKIN1";
						break;
					case "PS_WINDOW_LEFT_REAR":
						usage = Shader.findLegacyUsage("DiffuseSwatchAlpha", Platform.Prostreet_PC);
						shader = "WINDSHIELD";
						diffuse = "WINDOW_LEFT_REAR";
						ambient = "%_SKIN1";
						break;
					case "PS_WINDOW_RIGHT_REAR":
						usage = Shader.findLegacyUsage("DiffuseSwatchAlpha", Platform.Prostreet_PC);
						shader = "WINDSHIELD";
						diffuse = "WINDOW_RIGHT_REAR";
						ambient = "%_SKIN1";
						break;


					}
				} else if (plat == Platform.PC) {
					//real shader compiled with Diffuse
					if (normalmap != null) usage = Shader.get("DiffuseNormal");
					if (shader.equals("BRAKEDISC")) usage = Shader.get("DiffuseAlpha");
					if (shader.equals("DOORLINE") && normalmap != null) usage = Shader.get("DiffuseNormalAlpha");
					if (shader.equals("HEADLIGHTREFLECTOR")) {
						usage = Shader.get("DiffuseGlow");
						selfillumination = diffuse;
					}
//					if (texture.equals("TIRE_STYLE01")) usage = ShaderUsage.DiffuseNormalAlpha;
					if ("%_BADGING".equals(diffuse) && normalmap != null) usage = Shader.get("DiffuseNormalAlpha");
					if ("DAMAGE_N".equals(normalmap)) usage = Shader.get("DiffuseNormalSwatch");
					//vanilla plus
//					if (texture.equals("GRILL_02")) usage = ShaderUsage.DiffuseAlpha; 
//					if (texture.equals("%_ENGINE")) {
//						usage = ShaderUsage.DiffuseNormal;
//						normal = "%_ENGINE_N";
//					}
				} else if (plat == Platform.Prostreet_PC) {
					usage = Shader.findLegacyUsage("DiffuseAlpha", Platform.Prostreet_PC);
					if (normalmap != null) usage = Shader.findLegacyUsage("DiffuseNormalSwatchAlpha", Platform.Prostreet_PC);
					if ("DOORSEAM".equals(diffuse)) {
						usage = Shader.findLegacyUsage("DiffuseSwatchAlpha", Platform.Prostreet_PC);
						ambient = "DOORSEAM";
					}

				}
				
				bw.write("MATERIAL	"+mat+"	"+shader+"="+usage.getName()+"	"+diffuse+"=DIFFUSE");
				//normal, glow, swatch
				if (normalmap != null) bw.write("	"+normalmap+"=NORMALMAP");
				if (selfillumination != null) bw.write("	"+selfillumination+"=SELFILLUMINATION");
				if (ambient != null) bw.write("	"+ambient+"=AMBIENT");
				bw.write("\n");
				break;
				
			case "MARKER":
				iterator = 0;
				String uS="0";
				String vS="0";
				String wS="0";
				for (var s1 : l.split("	")) for (var s2 : s1.split(" ")) if (!s2.isEmpty()) {
					switch (iterator) {
					case 2:
						//positioner mesh name
						bw.write("MARKER	"+s2);
						break;
					case 3:
						//marker name
						bw.write("	"+s2);
						break;
					case 4:
						//marker part
						bw.write("	"+s2);
						break;
					case 5:
						//euler angle 1
//						bw.write("	"+s2);
						uS=s2;
						break;
					case 6:
						//euler angle 2
//						bw.write("	"+s2);
						vS=s2;
						break;
					case 7:
						//euler angle 3
//						bw.write("	"+s2);
						wS=s2;
						break;
					}
					iterator++;
				}
				//	rotations fix
				//	CTK				UCGT
				//	0 0 0			0	0	0			-> ok
				
				//	0 -90 0			0	-90	-180		-> specific ok
				
				//	0 0 -180		0	0	180			-> should be ok
				
				//	-70 180 90		180	-70.052	90		-> +/-90 ok
				//	70 180 -90		180	-70.052	-90
				//	10 0 90			0	-10.02	90
				//	-10 0 -90		0	-10.02	-90
				//	0 0 -90			0	0	-90
				//	0 0 90			0	0	90
				
				//	-25.26 90 180	0	-90	-25.283		-> 90 +/-180 ok
				//	25 90 180		0	-90	25.027
				//	0 90 -180		0	-90	0
				//	0.1 90 -180		0	-90	0.115
				//	-89.19 90 -180	0	-90	-90
				//	-89.19 90 -180	0	-90	-90

				//	89.19 -90 0		0	-90	90
				//	70 -90 0		0	-90	110		was broken in 1.1.2 (output 70 -270 0), the vS == +/- 90 case seemed to be completely wrong
				
				// 	89.19 180 180	90	0	0


				if (uS.equals("0") && vS.equals("-90") && wS.equals("0")) {uS = "0"; vS="-90"; wS="-180";}
				else if (vS.equals("90") && (wS.equals("180") || wS.equals("-180"))) {wS = uS; uS = "0"; vS = "-90";}
				else if ((vS.equals("180") || vS.equals("-180")) && (wS.equals("180") || wS.equals("-180"))) {vS = "0"; wS = "0";}
				else if ((wS.equals("90") || wS.equals("-90"))) {var tp = vS; vS = "-"+uS.replace("-", ""); uS = tp;}
				else if (vS.equals("90") || vS.equals("-90")) {
					double u = Double.parseDouble(uS);
					u = 180*Math.abs(u)/u - u;					
					uS = "0";
					vS = "-90";
					wS = ((int) u == u) ? Integer.toString((int)u) : Double.toString(u);
				}
				bw.write("	"+uS+"	"+vS+"	"+wS+"\n");
				break;
			}
		}//loop on config file lines
		br.close();
		if (plat == Platform.PC) bw.write("\nPlease indicate necessary Autosculpt links - these cannot be deducted from a CTK config or model. Sample (remove the # to enable) :\n"
				+ "#ASLINK	KITW01_BUMPER_FRONT_A	KITW01_FENDER_FRONT_LEFT_A,1,1,1,1	KITW01_FENDER_FRONT_RIGHT_A,1,1,1,1	KITW01_BUMPER_REAR_A,1,1,1,1	KITW01_SKIRT_LEFT_A,1,1,1,1	KITW01_SKIRT_RIGHT_A,1,1,1,1\r\n");
		bw.close();
	}

	public static Pair<String,String> findBlockAndNameInConfig(File f) throws IOException {
		var br = new BufferedReader(new FileReader(f));
		String l;
		String blockname = null;
		String filename = null;
		while ((l=br.readLine())!=null) {
			switch (l.split("	")[0].split(" ")[0]) { // support for both space and tab separators
			case "SETTING": {
				for (var s1 : l.split("	")) for (var s2 : s1.split(" ")) if (s2.contains("=")) {
					switch (s2.split("=")[0]) {
					case "FileName":
						String fileName = s2.split("=")[1];
						if (fileName.length() > 52) fileName = fileName.substring(0, 51);
						System.out.println("File name : "+fileName);
						filename = fileName;
						break;
					case "BlockName":
						String blockName = s2.split("=")[1];
						if (blockName.length() > 36) blockName = blockName.substring(0, 35);
						System.out.println("Block name : "+blockName);
						blockname = blockName;
						break;
					}
				}
				break;}

			}
		}//loop on config file lines
		br.close();
		return new Pair<>(blockname, filename);
	}
	
	//---------------------------------------------------------------------------------------------------
	//
	//									 HELPER FUNCTIONS
	//
	//---------------------------------------------------------------------------------------------------

	public void processParts() {
		
		var toRemove = new ArrayList<Part>(); // parts flagged to be removed to optimize the geometry (eg T0 autosculpt with no other actual morphtargets)
		
		// RENAME moved to part constructor
		
		if (!deleteParts.isEmpty()) {
//			System.out.println("parts to rename present :");
//			for (var k : renameParts.keySet()) {
//				System.out.println(k+" : "+renameParts.get(k));
//			}
			for (var p : parts) for (var r : deleteParts) if (p.name.contains(r)) {
				System.out.println("Deleting part "+p.name);
				toRemove.add(p);
			}
		}

		
		for (var p : parts) {		
			if (SAVE_removeInvalid) {if (!checkValid(toRemove, p)) continue;}
			optimizeAutosculpt(toRemove, p); 
		}
		

		if (USE_MULTITHREADING) {
			ExecutorService pool = Executors.newFixedThreadPool(Runtime.getRuntime().availableProcessors());
			for (final var p : parts){
			    pool.execute(() -> {
					if (p.isShallowCopy) return;

			    	try {
				    	computeMatsList(p); // IMPORTANT TO KEEP HERE
	//					globalizePartMarkers(p);
						if (SAVE_optimizeMaterials && p.strings != null && isUC()) { //these optimizations only work for UC
							p.subBlocks.remove(p.strings);
							p.strings = null;
						}	
		
						HashMap<Integer, Byte> shaderUsageIDs; //first int is either shader usage or shader hash
						shaderUsageIDs = new HashMap<>();
						if (p.mesh != null) {				
							for (var m : p.mesh.materials.materials) if (m.renderingOrder!=0) shaderUsageIDs.put(m.materialLighting , m.renderingOrder);
							for (var m : p.mesh.materials.materials) {
								m.tryGuessFEData(shaderUsageIDs);
								if (SAVE_optimizeMaterials) {
					    			m.removeUnneeded();
					    		} else {
		//							m.tryGuessTexturePriority();
		//							m.tryGuessFlags(this);
					    			m.tryGuessDefaultTex();
					    		}
							}
							for (var prio : priorities) if (p.name.contains(prio.partName)) {
		//						System.out.println("Changing render priorities for part "+p.name);
								for (var m : p.mesh.materials.materials) {
									for (var pair : prio.values) {
										if (m.equals(pair.getKey())) { //for some reason materials are NOT equal (materials are fucked up for some reason and have texture hashes repeated twice)
											//HOW IS IT NOT FINDING THE FUCKING MATERIALS
											m.TextureParam.clear();
											m.TextureParam.add(0);
											m.TextureParam.add(pair.getValue());
		//									m.usageSpecific1 = pair.getValue();
										}
									}
								}
							}
						}
						//TODO
						//FIXME
					    fixAutosculptMeshes(p);
			    	} catch (Exception e) {
			    		e.printStackTrace();
			    	}
			    });
			}
			pool.shutdown();
			try {
				pool.awaitTermination(10, TimeUnit.MINUTES);
			} catch (InterruptedException e) {
				e.printStackTrace();
			}
		} else { // useful for debugging
			for (var p : parts) {
		    	computeMatsList(p); // IMPORTANT TO KEEP HERE
//					globalizePartMarkers(p);
				if (SAVE_optimizeMaterials && p.strings != null) {
					p.subBlocks.remove(p.strings);
					p.strings = null;
				}	

				HashMap<Integer, Byte> shaderUsageIDs; //first int is either shader usage or shader hash
				shaderUsageIDs = new HashMap<>();
				if (p.mesh != null) {				
					for (var m : p.mesh.materials.materials) if (m.renderingOrder!=0) shaderUsageIDs.put(m.materialLighting , m.renderingOrder);
					for (var m : p.mesh.materials.materials) {
						m.tryGuessFEData(shaderUsageIDs);
						if (SAVE_optimizeMaterials) {	
			    			m.removeUnneeded();
			    		} else {
//							m.tryGuessTexturePriority();
//							m.tryGuessFlags(this);
			    			m.tryGuessDefaultTex();
			    		}
					}
					for (var prio : priorities) if (p.name.contains(prio.partName)) {
//						System.out.println("Changing render priorities for part "+p.name);
						for (var m : p.mesh.materials.materials) {
							for (var pair : prio.values) {
								if (m.equals(pair.getKey())) { //for some reason materials are NOT equal (materials are fucked up for some reason and have texture hashes repeated twice)
									//HOW IS IT NOT FINDING THE FUCKING MATERIALS
									m.TextureParam.clear();
									m.TextureParam.add(0);
									m.TextureParam.add(pair.getValue());
//									m.usageSpecific1 = pair.getValue();
								}
							}
						}
					}
				}
			    fixAutosculptMeshes(p);
			}
		}
		
		parts.removeAll(toRemove);
		
		var toAdd = new ArrayList<Part>(); // parts flagged to be added (eg missing LODs)

		if (SAVE_copyMissingLODs) for (var p : parts) checkAndCopyMissingLODs(toAdd, p);
		// will fuck up LODs for some copied parts if not done here
		parts.addAll(toAdd);
		toAdd.clear();

		if (!copyParts.isEmpty()) {
			for (var p : parts) for (var c : copyParts) if (p.name.contains(c.get(0))) {
				System.out.println("Copying part "+p.name);
				for (int i=1; i< c.size(); i++) {
					toAdd.add(new Part(p, carname, p.name.replace(c.get(0), c.get(i))));
				}
			}
		}
		parts.addAll(toAdd);
		
		if (SAVE_protectModel) for (var p : parts) {
				if (p.header != null) p.header.partName = "";
		}
	}

	@SuppressWarnings("unlikely-arg-type")
	public void globalizePartMarkers(Part p) {
		// GLOBAL MARKERS STORAGE
		if (p.mpoints != null) for (var mp : p.mpoints.mpoints) {
			mp.part = p;
//			mp.tryGuessName(this);
			if (!this.mpointsPositions.contains(mp)) { //this was problematic, not anymore
				this.mpointsPositions.add(new MPointPositionCube(mp));
			}else {
				// if there's already the exact same marker, affect it to more parts
//				mpoints.get(mpoints.indexOf(mp)).parts.add(p);
				mpointsPositions.get(mpointsPositions.indexOf(mp)).mpoints.add(mp);
			}
			mpointsAll.add(mp);
		}
	}
	
	public void computeMarkersList() {
		for (var mpc : mpointsPositions) {
			String name = "_"+ Hash.getBIN(mpc.mpoints.get(0).nameHash) + "_" + mpc.mpoints.get(0).part.kit;
			int duplicate = 0;
			for (var m2 : mpointsPositions) if (m2 != mpc) {
				if (m2.mpoints.get(0).uniqueName.contains(name)) {
					duplicate++;
				}
			}
			if (duplicate != 0) {
				name += "-"+duplicate;
			}
			for (var mp : mpc.mpoints) mp.uniqueName = name;
		}
	}

	private void computeMatsList(Part p) {
		
		// MESH MATERIALS OPTIMIZATION + GLOBAL MATERIALS (only the global materials part should be kept here)
		
		
		if (p.mesh != null) if (p.mesh.materials != null) for (var m : p.mesh.materials.materials) {	
			m.tryGuessHashes(p);

			//destructive tests 
//				m.tryGuessUsageSpecific();
//				m.tryGuessFlags(this);
//				m.tryGuessDefaultTex();

			
			
			if (!materials.contains(m)) { 
				// if the global materials list doesn't contain a material matching this one, add it
				// matching here means it has the same texture hashes, shader usage, etc but not the same mesh data
				// this gets random vertex and triangle data, these are ignored for that list and will be computed if a mesh is imported
				materials.add(m); 
				var name = m.generateName().replace(carname+"_", "").replace("KIT00_", "");
				if (name.length()>38) name = name.substring(0, 38);
				int duplicate = 0;
				for (var m2 : materials) {
					if (m2.uniqueName.contains(name)) {
						duplicate++;
					}
				}
				if (duplicate != 0) {
					name += "-"+duplicate;
				}
				m.uniqueName = name;

			} else {
				// if the material already exists, we'll need the name for model exporting
				m.uniqueName = materials.get(materials.indexOf(m)).uniqueName;
			}
		}
	}

	public static boolean checkValid(List<Part> toRemove, Part p) {
		boolean valid = true;
		
		if (p.kit == null) valid = false;
		if (!"A".equals(p.lod) && !"B".equals(p.lod) && !"C".equals(p.lod) && !"D".equals(p.lod) && !"E".equals(p.lod)) valid = false;
		
		if (!valid) {
			toRemove.add(p);
			System.out.println("Invalid part : "+p.name);
		}
		return valid;
	}
	
	public void checkAndCopyMissingLODs(List<Part> toAdd, Part p) {
		
		for (var part : toAdd) if (part.kit.equals(p.kit) && part.part.equals(p.part)) return;
		
		@SuppressWarnings("hiding")
		Part A=null;
		@SuppressWarnings("hiding")
		Part B=null;
		Part C=null;
		Part D=null;
		Part E=null;
		for (var p2 : parts) if (p2.kit.equals(p.kit) && p2.part.equals(p.part)) {
			if (p2.lod.equals("A")) A = p2;
			if (p2.lod.equals("B")) B = p2;
			if (p2.lod.equals("C")) C = p2;
			if (p2.lod.equals("D")) D = p2;
			if (p2.lod.equals("E")) E = p2;
		}
		if (D != null && A == null && B == null && C == null) return; //ignore copying lod D to A, B and C
		
//		System.out.println(p.name+" has A : "+(A!=null)+", has B : "+(B!=null)+", has C : "+(C!=null));

		if (A == null && B != null) toAdd.add(A = new Part(B, carname, B.kit+"_"+B.part+"_A"));
		if (A == null && C != null) toAdd.add(A = new Part(C, carname, C.kit+"_"+C.part+"_A"));
		if (B == null && A != null) toAdd.add(B = new Part(A, carname, A.kit+"_"+A.part+"_B"));
		assert B!=null; //B cannot be null since there's at least one part that isn't (the one from which the method got called)
		if (C == null) toAdd.add(C = new Part(B, carname, B.kit+"_"+B.part+"_C"));
		if (isUC()) {
			//UC goes up to LOD D
			if (SAVE_copyLOD_D && D == null && p.kit.equals("KIT00")) {
				toAdd.add(D = new Part(C, carname, C.kit+"_"+C.part+"_D"));
			}
		} else {
			//up to LOD E
			if (D == null) toAdd.add(D = new Part(C, carname, C.kit+"_"+C.part+"_D"));
			if (SAVE_copyLOD_D && E == null && p.kit.equals("KIT00")) {
				toAdd.add(E = new Part(D, carname, D.kit+"_"+D.part+"_E"));
			}
		}
		
		
	}

	public void optimizeAutosculpt(List<Part> toRemove, Part p) {
		// AUTOSCULPT OPTIMIZATION
		
		int numZonesFound = 0;
		Part potentialUselessT0 = null;
		//link autosculpt zones
		for (var p2 : parts) if (p2 != p) {
			if (p2.part == null) {
//				System.out.println("NULL part detection on part "+p.name); //???
				continue;
			}
//			System.out.println(p2.kit+" "+p2.part+" "+p2.lod);
			if ((p2.part.substring(0, p2.part.length()-1).equals(p.part+"_T") || p2.part.substring(0, p2.part.length()-2).equals(p.part+"_T"))
					&& p2.kit.equals(p.kit) && p2.lod.equals(p.lod)) { // as zone found
				potentialUselessT0 = p2;
				numZonesFound++;
			}
		}
		
		if (SAVE_removeUselessAutosculptParts) if (numZonesFound == 1 && toRemove != null) { 
			//if only one zone detected, check whether it is T0, if yes yeet it, it should have no point existing
			toRemove.add(potentialUselessT0);
		}
		
		if (p.asZones != null) {
			if (numZonesFound < 2) { //preexisting but no as zones detected
				p.subBlocks.remove(p.asZones);
				p.asZones = null;
//					System.out.println("Removed unused autosculpt zones on "+p.name);
			}
		} else if (numZonesFound > 1) { //nothing preexisting but as zones detected
			p.asZones = new AutosculptZones();
			p.asZones.zones = p.generateASZones();
			p.subBlocks.add(p.asZones);
//			System.out.println("Added autosculpt zones on "+p.name);
		}
	}
	
	public void updateHashes() {
		Hash.addBinHash(carname);
		
		try {
			for (var p : parts) {
				Hash.addBinHash(p.header.partName);
			} 
			
		} catch (@SuppressWarnings("unused") Exception e) {
			//header is null or smth
		}
		
		try {
			BufferedReader br = new BufferedReader(new FileReader(new File("data/textures")));
			String tex;
			while ((tex = br.readLine())!=null) if (!tex.isBlank() && !tex.startsWith("#") && !tex.startsWith("//")){
				Hash.addBinHash(carname + "_" + tex);
			}
			
			
			br = new BufferedReader(new FileReader(new File("data/gentextures")));
			while ((tex = br.readLine())!=null) if (!tex.isBlank() && !tex.startsWith("#") && !tex.startsWith("//")){
				Hash.addBinHash(tex);
			}

			br = new BufferedReader(new FileReader(new File("data/lighting")));
			while ((tex = br.readLine())!=null) if (!tex.isBlank() && !tex.startsWith("#") && !tex.startsWith("//")){
				Hash.addBinHash(tex);
			}

			br = new BufferedReader(new FileReader(new File("data/mpoints")));
			while ((tex = br.readLine())!=null) if (!tex.isBlank() && !tex.startsWith("#") && !tex.startsWith("//")){
				Hash.addBinHash(tex);
				for (int as=0; as<11; as++) {
					Hash.addBinHash(tex + "_T" + as);
				}
			}
			
			br = new BufferedReader(new FileReader(new File("data/worldtextures")));
			while ((tex = br.readLine())!=null) if (!tex.isBlank() && !tex.startsWith("#") && !tex.startsWith("//")){
				Hash.addBinHash(tex);
			}
			
//			br = new BufferedReader(new FileReader(new File("data/stuff")));
//			while ((tex = br.readLine())!=null){
//				l.add(new Hash(tex.strip()));
//			}
			br.close();
		} catch (Exception e) {
			e.printStackTrace();
		}
	}

	public void prepare() {
		long t = System.currentTimeMillis();
		//process stuff on parts
		if (SAVE_processParts) processParts();
		if(SAVE_checkModel) checkModel();
		if (!SAVE_makeDataBlock) {
			geomHeader.subBlocks.remove(geomHeader.geomData);
			geomHeader.geomData = null;
		}
		//sort things once again just in case
		if (SAVE_sortEverythingByName) {
			if (SAVE_useOffsetsTable) parts.sort(new PartSorterLodKitName());
			materials.sort(new MaterialsSorterName());
			for (var mpc : mpointsPositions) mpc.mpoints.sort(new MPointSorterName());
			mpointsPositions.sort(new MPointPosSorterName());
		}
		if (!SAVE_useOffsetsTable) parts.sort(new PartSorterBinKey());

		
		System.out.println("Geometry checked and prepared in "+(System.currentTimeMillis()-t)+" ms.");
	}
	
	public void rebuild() {
		
		if (USE_MULTITHREADING) {
			ExecutorService pool = Executors.newFixedThreadPool(Runtime.getRuntime().availableProcessors());
			for (final var p : parts){
			    pool.execute(() -> {
			    	try {
			        	rebuildPart(p);
			    	} catch (Exception e) {
			    		System.out.println("Error rebuilding part "+p.name+": "+e.getMessage());
			    		e.printStackTrace();
			    	}
			    });
			}
			pool.shutdown();
			try {
				pool.awaitTermination(10, TimeUnit.MINUTES);
			} catch (InterruptedException e) {
				e.printStackTrace();
			}
		} else { // useful for debugging
			for (var p : parts) {
	        	rebuildPart(p);
			}
		}
		
        for (var mp : mpointsAll) if (mp.verts.size()>0 && !mp.initialized) {

        	//don't know what that did but seems pointless
//        	for (var mp2 : mpointsAll) if (mp2 != mp && mp2.uniqueName.equals(mp.uniqueName) && mp2.verts.size()>0) {
//        		mp.verts = mp2.verts;
//        	}
        	
        	//calculate mpoint coords
        	VertexData3 avgPos = new VertexData3(0,0,0);
        	for (var v : mp.verts) {
        		avgPos.x += v.x;
        		avgPos.y += v.y;
        		avgPos.z += v.z;
        	}
        	mp.positionX = avgPos.x / mp.verts.size();
        	mp.positionY = avgPos.y / mp.verts.size();
        	mp.positionZ = avgPos.z / mp.verts.size();
        	
        	
        	if (Float.isNaN(mp.positionX) || Float.isNaN(mp.positionY) || Float.isNaN(mp.positionZ)) System.out.println("NaN position for "+mp.uniqueName);
        	if (mp.positionX == 0 && mp.positionY == 0 && mp.positionZ == 0) System.out.println("Marker "+mp.uniqueName+ " has coordinates (0,0,0)");
        	
        	for (var mp2 : mpointsAll) if (mp2 != mp && mp2.uniqueName.equals(mp.uniqueName)) {
        		mp2.positionX = mp.positionX;
        		mp2.positionY = mp.positionY;
        		mp2.positionZ = mp.positionZ;
        	}
        	mp.initialized = true;

        } else if (!mp.initialized) System.out.println("Warning : Marker %s not found in model !".formatted(mp.uniqueName));
//        geom.mpointsAll.clear();
//        for (var p : geom.parts) geom.globalizePartMarkers(p);
//        geom.computeMarkersList();
        IMPORT_flipV = false; //reset
        
        //i don't know why this was in saving before, hopefully won't break anything
        prepare();
	}

	public void rebuildPart(Part p) {
		
		if (p.isShallowCopy) return;
		//sort materials by name and add the materials data back to the mesh
//        	if (Geometry.SAVE_sortEverythingByName) p.mesh.materials.materials.sort(new MaterialsSorterName());
		//same order as in config file
//        	else 
		p.mesh.materials.materials.sort(new MaterialsSorterGlobalList(this));
		
		p.mesh.verticesBlocks.clear();
		p.mesh.triangles.triangles.clear();
		
		//make hashmaps for textures and shaders
		
		//    ID		TEX/SHAD        USAGE
		HashMap<Integer, Pair<Integer, Integer>> texturesAndUsage = new HashMap<>();
		HashMap<Pair<Integer, Integer>, Integer> texturesIDs = new HashMap<>();
//        	HashMap<Integer, Pair<Integer, Integer>> shadersAndUsage = new HashMap<Integer, Pair<Integer, Integer>>();
		HashMap<Integer , Integer> shadersOnly = new HashMap<>();
		HashMap<Integer , Integer> shadersIDs = new HashMap<>();

		List<TextureUsage> allTextureUsages = new ArrayList<>();
		List<Shader> allShaderUsages = new ArrayList<>();
		
		int texi = 0;
		int shai = 0;

		int numTriangles = 0;
		int numTrianglesEXTRA = 0;

		boolean legacy = switch (p.mesh.platform) {
		case PC:
		case X360:
		case PS3:
			yield false;
		case Carbon_PC:
		case Prostreet_PC:
		case Prostreet_X360:
			yield true;
		};
		
		for (var m : p.mesh.materials.materials) {
			switch (p.mesh.platform) {
			case PC:
			case Prostreet_PC:
			case Prostreet_X360:
			case Carbon_PC:
				m.verticesBlock.vertexFormat = m.shader.vertexFormat_PC;
				break;
			case X360:
				m.verticesBlock.vertexFormat = m.shader.vertexFormat_X360;
				break;
			case PS3:
				m.verticesBlock.vertexFormat = m.shader.vertexFormat_PS3;
				break;
			}
			
			p.mesh.verticesBlocks.add(m.verticesBlock);
			p.mesh.triangles.triangles.addAll(m.triangles);
			numTriangles += m.triangles.size();
			p.mesh.triangles.triangles.addAll(m.trianglesReduced);
			numTrianglesEXTRA += m.trianglesReduced.size();
			
			
			if ((	(IMPORT_Tangents == SettingsImport_Tangents.LOW && m.needsTangentsLow()) || 
					(IMPORT_Tangents == SettingsImport_Tangents.HIGH && m.needsTangentsHigh()) || 
					(IMPORT_Tangents == SettingsImport_Tangents.MANUAL && m.useTangents == true) ||
					IMPORT_Tangents == SettingsImport_Tangents.ON )
					
					&& m.verticesBlock.vertexFormat.hasTangents() && m.verticesBlock.vertexFormat.hasNormals()) {
				
				addToTangents(m);
				normalizeTangents(m.verticesBlock.vertices);
			}
			
			if (IMPORT_calculateVertexColors && m.verticesBlock.vertexFormat.hasColor() && m.verticesBlock.vertexFormat.hasNormals()) {
				for (var v : m.verticesBlock.vertices) {
					// -1 to 1 -> 20 to 255
					int color;
					if (!p.header.partName.contains("WHEEL") && !p.header.partName.contains("BRAKE_") && !p.header.partName.contains("BRAKEROTOR"))
						color = Math.max(VertexColorBrightnessMin, Math.min(VertexColorBrightnessMax, (int)((v.norm[Z]+VertexColorBrightnessNormalOffset)*VertexColorBrightnessFactor)));
					else color = Math.max(VertexColorBrightnessMinWheel, Math.min(VertexColorBrightnessMaxWheel, (int)((-v.norm[Y]+VertexColorBrightnessNormalOffsetWheel)*VertexColorBrightnessFactorWheel)));
					v.color[R] = color/255.0f;
					v.color[G] = color/255.0f;
					v.color[B] = color/255.0f;
				}
			}
			
//        		if (!shadersAndUsage.containsValue(new Pair<Integer,Integer>(m.ShaderHash.binHash, m.shaderUsage.getKey()))) {
//       			shadersAndUsage.put(shadersAndUsage.size(), new Pair<Integer,Integer>(m.ShaderHash.binHash, m.shaderUsage.getKey()));
//        		}
			if (m.materialLighting != 0) if (!shadersOnly.containsValue(m.materialLighting)) {
				shadersOnly.put(shai, m.materialLighting);
				shadersIDs.put(m.materialLighting, shai);
				shai++;
			}
			if (!allShaderUsages.contains(m.shader)) allShaderUsages.add(m.shader);

			//m.shaderUsage.getClass() != ShaderUsage.Legacy.class && 
			if (!legacy && m.textureUsages.size() > 0) for (int i=0; i<m.TextureHashes.size(); i++) {
				if (!texturesAndUsage.containsValue(new Pair<>(m.TextureHashes.get(i), m.textureUsages.get(i).getKey()))) {
						texturesAndUsage.put(texi, new Pair<>(m.TextureHashes.get(i), m.textureUsages.get(i).getKey()));
						texturesIDs.put(new Pair<>(m.TextureHashes.get(i), m.textureUsages.get(i).getKey()), texi);
						texi++;
					}
				if (!allTextureUsages.contains(m.textureUsages.get(i))) allTextureUsages.add(m.textureUsages.get(i));
			}
			else for (int i=0; i<m.TextureHashes.size(); i++) {
				if (!texturesAndUsage.containsValue(new Pair<>(m.TextureHashes.get(i), 0))) {
						texturesAndUsage.put(texi, new Pair<>(m.TextureHashes.get(i), 0));
						texturesIDs.put(new Pair<>(m.TextureHashes.get(i), 0), texi);
						texi++;
					}
				if (i < m.textureUsages.size() && !allTextureUsages.contains(m.textureUsages.get(i))) allTextureUsages.add(m.textureUsages.get(i)); //for the strings block
			}

			if (legacy && m.textureUsages.size() < m.TextureHashes.size()) {
				System.out.print("WARNING : missing texture usages on shader "+m.shader.getName()+", shaders_legacy needs tweaking!"
						+ "\nINFO : material textures : ");
				for (int i=0; i<m.TextureHashes.size(); i++) System.out.print(Hash.getBIN(m.TextureHashes.get(i))+" ");
				System.out.print("/ usages : ");
				for (int i=0; i<m.textureUsages.size(); i++) System.out.print(m.textureUsages.get(i).getName()+" ");
				System.out.println();
			}
		}
		
//        	System.out.println(texturesAndUsage);
		
		//post-treatment
		//--- header ---
		//calculate triangle count
		//calculate textures count
		//calculate shaders count
		//calculate bounds
		p.header.NumPolys = p.mesh.triangles.triangles.size(); //total with EXTRA ??? or numTriangles
		p.header.NumTextureTableEntries = (byte) texturesAndUsage.size();
		p.header.NumLightMaterials = (byte) shadersOnly.size();
		p.computeBounds();
		//--- texusage ---
		//fill in the texusage pairs
		p.texusage.texusage.clear();
		for (int i=0; i<texturesAndUsage.size(); i++) {
			p.texusage.texusage.add(texturesAndUsage.get(i));
		}
		//--- strings ---
		//fill in the strings based on mesh shader usages
		p.strings.strings.clear();
		allTextureUsages.forEach(tu -> p.strings.strings.add(tu.getName()));
		//--- shaders ---
		//fill in the shaders binhashes
		for (int i=0; i<shadersOnly.size(); i++) p.shaderlist.shaders.add(shadersOnly.get(i));

		//=== mesh ===
		//--- info ---
		//numMaterials, numTriangles, numVertices
		p.mesh.info.numMaterials = p.mesh.materials.materials.size();
		p.mesh.info.numTriangles = numTriangles;
		p.mesh.info.numTrianglesExtra = numTrianglesEXTRA;

		p.mesh.info.numVertices = 0;
		for (var vb : p.mesh.verticesBlocks) p.mesh.info.numVertices += vb.vertices.size();
		
		int triVertI = 0;
		//--- materials ---
		//for each material :
		//numVertices, toVertID
		//shaderID, textureIDs
		//verticesDataLength
		for (var m : p.mesh.materials.materials) {
			
			m.IndexData = triVertI; //actually concerns triangles
			m.ReducedIndexData = m.IndexData + m.triangles.size()*3;
			m.NumIndices = m.ReducedIndexData - m.IndexData;
			triVertI = m.ReducedIndexData + m.trianglesReduced.size()*3;
			m.NumReducedIndices = m.trianglesReduced.size()*3;
			
			
			int shaderid;
			if (m.materialLighting != 0) shaderid = shadersIDs.get(m.materialLighting);
			else shaderid = -1;
			m.LightMaterialNumber = (byte) shaderid;
			m.textureIDs.clear();
			if (!legacy && m.textureUsages.size() > 0) for (int i=0; i<m.TextureHashes.size(); i++) {
				int texid = texturesIDs.get(new Pair<>(m.TextureHashes.get(i), m.textureUsages.get(i).getKey()));
				m.textureIDs.add((byte) texid);
			} else {
				for (int i=0; i<m.TextureHashes.size(); i++) {
					int texid = texturesIDs.get(new Pair<>(m.TextureHashes.get(i), 0));
					m.textureIDs.add((byte) texid);
				}
			}
			if (legacy) {
				m.TextureParam.clear();
				for (int i=0; i<m.TextureHashes.size(); i++) m.TextureParam.add(allTextureUsages.indexOf(m.textureUsages.get(i)));
			}
			if ((p.mesh.platform == Platform.X360)) m.SizeofVertexData = m.verticesBlock.vertices.size()*m.shader.vertexFormat_X360.getLength();
			else m.SizeofVertexData = m.verticesBlock.vertices.size()*m.shader.vertexFormat_PC.getLength();
		}
		
		//--- shadersusage ---
		//fill in the shaders usage
		if (!legacy && p.mesh.shaders != null) {
			p.mesh.shaders.shaders.clear();
			for (var s : allShaderUsages) p.mesh.shaders.shaders.add(s.getKey());
		}
		//--- vertices (several blocks) ---
		//normally already filled in
		//--- triangles (one block) ---
		//normally already filled in
		//--- autosculpt linking ---
		//already filled in
		//--- autosculpt zones ---
		//recalculated at export time
		
		p.rebuildSubBlocks();
	}
	
	private static void addToTangents(Material m) {
		var verts = m.verticesBlock.vertices;
		for (var t : m.triangles) {
		    verts.get(t.vert0).tan[X] += 
		    		((verts.get(t.vert2).tex[0][V]-verts.get(t.vert0).tex[0][V]) * 
		    				(verts.get(t.vert1).pos[X]-verts.get(t.vert0).pos[X]) - 
		    				(verts.get(t.vert1).tex[0][V]-verts.get(t.vert0).tex[0][V]) * 
		    				(verts.get(t.vert2).pos[X]-verts.get(t.vert0).pos[X])) / 
		    		((verts.get(t.vert1).tex[0][U]-verts.get(t.vert0).tex[0][U]) * 
		    				(verts.get(t.vert2).tex[0][V]-verts.get(t.vert0).tex[0][V]) - 
		    				(verts.get(t.vert2).tex[0][U]-verts.get(t.vert0).tex[0][U]) * 
		    				(verts.get(t.vert1).tex[0][V]-verts.get(t.vert0).tex[0][V]));
		    verts.get(t.vert0).tan[Y] += 
		    		((verts.get(t.vert2).tex[0][V]-verts.get(t.vert0).tex[0][V]) * 
		    				(verts.get(t.vert1).pos[Y]-verts.get(t.vert0).pos[Y]) - 
		    				(verts.get(t.vert1).tex[0][V]-verts.get(t.vert0).tex[0][V]) * 
		    				(verts.get(t.vert2).pos[Y]-verts.get(t.vert0).pos[Y])) / 
		    		((verts.get(t.vert1).tex[0][U]-verts.get(t.vert0).tex[0][U]) * 
		    				(verts.get(t.vert2).tex[0][V]-verts.get(t.vert0).tex[0][V]) - 
		    				(verts.get(t.vert2).tex[0][U]-verts.get(t.vert0).tex[0][U]) * 
		    				(verts.get(t.vert1).tex[0][V]-verts.get(t.vert0).tex[0][V]));
		    verts.get(t.vert0).tan[Z] += 
		    		((verts.get(t.vert2).tex[0][V]-verts.get(t.vert0).tex[0][V]) * 
		    				(verts.get(t.vert1).pos[Z]-verts.get(t.vert0).pos[Z]) - 
		    				(verts.get(t.vert1).tex[0][V]-verts.get(t.vert0).tex[0][V]) * 
		    				(verts.get(t.vert2).pos[Z]-verts.get(t.vert0).pos[Z])) / 
		    		((verts.get(t.vert1).tex[0][U]-verts.get(t.vert0).tex[0][U]) * 
		    				(verts.get(t.vert2).tex[0][V]-verts.get(t.vert0).tex[0][V]) - 
		    				(verts.get(t.vert2).tex[0][U]-verts.get(t.vert0).tex[0][U]) * 
		    				(verts.get(t.vert1).tex[0][V]-verts.get(t.vert0).tex[0][V]));
		    verts.get(t.vert1).tan[X] += 
		    		((verts.get(t.vert2).tex[0][V]-verts.get(t.vert0).tex[0][V]) * 
		    				(verts.get(t.vert1).pos[X]-verts.get(t.vert0).pos[X]) - 
		    				(verts.get(t.vert1).tex[0][V]-verts.get(t.vert0).tex[0][V]) * 
		    				(verts.get(t.vert2).pos[X]-verts.get(t.vert0).pos[X])) / 
		    		((verts.get(t.vert1).tex[0][U]-verts.get(t.vert0).tex[0][U]) * 
		    				(verts.get(t.vert2).tex[0][V]-verts.get(t.vert0).tex[0][V]) - 
		    				(verts.get(t.vert2).tex[0][U]-verts.get(t.vert0).tex[0][U]) * 
		    				(verts.get(t.vert1).tex[0][V]-verts.get(t.vert0).tex[0][V]));
		    verts.get(t.vert1).tan[Y] += 
		    		((verts.get(t.vert2).tex[0][V]-verts.get(t.vert0).tex[0][V]) * 
		    				(verts.get(t.vert1).pos[Y]-verts.get(t.vert0).pos[Y]) - 
		    				(verts.get(t.vert1).tex[0][V]-verts.get(t.vert0).tex[0][V]) * 
		    				(verts.get(t.vert2).pos[Y]-verts.get(t.vert0).pos[Y])) / 
		    		((verts.get(t.vert1).tex[0][U]-verts.get(t.vert0).tex[0][U]) * 
		    				(verts.get(t.vert2).tex[0][V]-verts.get(t.vert0).tex[0][V]) - 
		    				(verts.get(t.vert2).tex[0][U]-verts.get(t.vert0).tex[0][U]) * 
		    				(verts.get(t.vert1).tex[0][V]-verts.get(t.vert0).tex[0][V]));
		    verts.get(t.vert1).tan[Z] += 
		    		((verts.get(t.vert2).tex[0][V]-verts.get(t.vert0).tex[0][V]) * 
		    				(verts.get(t.vert1).pos[Z]-verts.get(t.vert0).pos[Z]) - 
		    				(verts.get(t.vert1).tex[0][V]-verts.get(t.vert0).tex[0][V]) * 
		    				(verts.get(t.vert2).pos[Z]-verts.get(t.vert0).pos[Z])) / 
		    		((verts.get(t.vert1).tex[0][U]-verts.get(t.vert0).tex[0][U]) * 
		    				(verts.get(t.vert2).tex[0][V]-verts.get(t.vert0).tex[0][V]) - 
		    				(verts.get(t.vert2).tex[0][U]-verts.get(t.vert0).tex[0][U]) * 
		    				(verts.get(t.vert1).tex[0][V]-verts.get(t.vert0).tex[0][V]));
		    verts.get(t.vert2).tan[X] += 
		    		((verts.get(t.vert2).tex[0][V]-verts.get(t.vert0).tex[0][V]) * 
		    				(verts.get(t.vert1).pos[X]-verts.get(t.vert0).pos[X]) - 
		    				(verts.get(t.vert1).tex[0][V]-verts.get(t.vert0).tex[0][V]) * 
		    				(verts.get(t.vert2).pos[X]-verts.get(t.vert0).pos[X])) / 
		    		((verts.get(t.vert1).tex[0][U]-verts.get(t.vert0).tex[0][U]) * 
		    				(verts.get(t.vert2).tex[0][V]-verts.get(t.vert0).tex[0][V]) - 
		    				(verts.get(t.vert2).tex[0][U]-verts.get(t.vert0).tex[0][U]) * 
		    				(verts.get(t.vert1).tex[0][V]-verts.get(t.vert0).tex[0][V]));
		    verts.get(t.vert2).tan[Y] += 
		    		((verts.get(t.vert2).tex[0][V]-verts.get(t.vert0).tex[0][V]) * 
		    				(verts.get(t.vert1).pos[Y]-verts.get(t.vert0).pos[Y]) - 
		    				(verts.get(t.vert1).tex[0][V]-verts.get(t.vert0).tex[0][V]) * 
		    				(verts.get(t.vert2).pos[Y]-verts.get(t.vert0).pos[Y])) / 
		    		((verts.get(t.vert1).tex[0][U]-verts.get(t.vert0).tex[0][U]) * 
		    				(verts.get(t.vert2).tex[0][V]-verts.get(t.vert0).tex[0][V]) - 
		    				(verts.get(t.vert2).tex[0][U]-verts.get(t.vert0).tex[0][U]) * 
		    				(verts.get(t.vert1).tex[0][V]-verts.get(t.vert0).tex[0][V]));
		    verts.get(t.vert2).tan[Z] += 
		    		((verts.get(t.vert2).tex[0][V]-verts.get(t.vert0).tex[0][V]) * 
		    				(verts.get(t.vert1).pos[Z]-verts.get(t.vert0).pos[Z]) - 
		    				(verts.get(t.vert1).tex[0][V]-verts.get(t.vert0).tex[0][V]) * 
		    				(verts.get(t.vert2).pos[Z]-verts.get(t.vert0).pos[Z])) / 
		    		((verts.get(t.vert1).tex[0][U]-verts.get(t.vert0).tex[0][U]) * 
		    				(verts.get(t.vert2).tex[0][V]-verts.get(t.vert0).tex[0][V]) - 
		    				(verts.get(t.vert2).tex[0][U]-verts.get(t.vert0).tex[0][U]) * 
		    				(verts.get(t.vert1).tex[0][V]-verts.get(t.vert0).tex[0][V]));
		}
	}
	
	private static void normalizeTangents(List<Vertex> vertices) {
		// Normalize tangents
	    for (var v : vertices) {
	        double nx = v.norm[X];
	        double ny = v.norm[Y];
	        double nz = v.norm[Z];

	        double tx = v.tan[X];
	        double ty = v.tan[Y];
	        double tz = v.tan[Z];

	        // Gram-Schmidt orthogonalize
	        double dot = nx * tx + ny * ty + nz * tz;
	        tx -= nx * dot;
	        ty -= ny * dot;
	        tz -= nz * dot;

	        // Normalize the tangent
	        double length = Math.sqrt(tx * tx + ty * ty + tz * tz);
	        v.tan[X] = (float) (tx / length);
	        v.tan[Y] = (float) (ty / length);
	        v.tan[Z] = (float) (tz / length);
	        v.tan[W] = 1.0f;
	    }
	}

	public void fixAutosculptMeshes(Part p) {
		if (p.asZones != null) {
			List<Part> asParts = new ArrayList<>();
			asParts.add(0, p);
			for (var p2 : parts) if (p.asZones.zones.contains(p2.header.binKey) && !p2.isShallowCopy) asParts.add(p2);
			
			boolean invalidateVertsGlobal = true;
			
			ArrayList<Pair<Vertex,Vertex>> swapNormals = new ArrayList<>();
			
			//loop on each material for all autosculpt parts
			matsloop: for (int mat=0; mat<p.mesh.materials.materials.size(); mat++) {
				boolean invalidateVertsMat = true;
				if (forceAsFixOnParts.contains(p.name)) {
					invalidateVertsGlobal = true;
	    			invalidateVertsMat = true;
				} else {
					for (var p2 : asParts) {
			    		if (p2
			    				.mesh.materials.materials.get(mat)
			    				.triangles.size() 
			    				!= p
			    				.mesh.materials.materials.get(mat)
			    				.triangles.size()) {
			    			System.out.println("Warning : Different triangle counts across Autosculpt zones on part "+p.header.partName+", Autosculpt may break, please check your model !");
			    			break matsloop; //avoids further issues for the current part
			    		}
			    		if (p2.mesh.materials.materials.get(mat).verticesBlock.vertices.size() != p.mesh.materials.materials.get(mat).verticesBlock.vertices.size()) {
	//		        			System.out.println("Different vertices counts across autosculpt zones on part "+p.header.partName);
			    			invalidateVertsGlobal = true;
			    			invalidateVertsMat = true;
			    		}
					}
				}
				if (invalidateVertsMat) {
					//rebuild a temporary triangle list for the affected material of each part, directly referencing vertices
					ArrayList<ArrayList<Vertex[]>> partsTris = new ArrayList<>();

					for (var p2 : asParts) {
						ArrayList<Vertex[]> tris = new ArrayList<>();
						partsTris.add(tris);
						for (var t : p2.mesh.materials.materials.get(mat).triangles) {
							tris.add(new Vertex[] {p2.mesh.materials.materials.get(mat).verticesBlock.vertices.get(t.vert0),
									p2.mesh.materials.materials.get(mat).verticesBlock.vertices.get(t.vert1),
									p2.mesh.materials.materials.get(mat).verticesBlock.vertices.get(t.vert2)});
						}
						p2.mesh.materials.materials.get(mat).triangles.clear();
						p2.mesh.materials.materials.get(mat).verticesBlock.vertices.clear();
					}
					
					// UNTIL THAT POINT EVERYTHING IS WELDED

					//now make up vertices lists back from the triangles checking that all parts find an already existing vert or not
					//assuming all parts have the same amount of triangles and the same material sorting and triangles offsets
					for (int i=0; i<partsTris.get(0).size(); i++) {
						//loop on triangles
						for (int v=0; v<3; v++) {
							//loop on all 3 vertices of each triangle
							
							boolean alreadyExisting = true;
							for (int p2=0; p2<asParts.size(); p2++) {
								if (!asParts.get(p2).mesh.materials.materials.get(mat) .verticesBlock.vertices.contains(partsTris.get(p2).get(i)[v])) {
									//if one of the parts doesn't have the corresponding vertex in its vertices
									alreadyExisting = false;
									break;
								}
							}
							
							if (!alreadyExisting) {
								// add a vertex to all parts if it's missing in at least one
								for (int p2=0; p2<asParts.size(); p2++) {
									asParts.get(p2).mesh.materials.materials.get(mat) .verticesBlock.vertices.add(partsTris.get(p2).get(i)[v]);
								}
							}
						}

						// NEW RE-INDEXING METHOD
						// enforces correct indexes as much as it can (solves the PS KIT03 issue), slower
						
						int finalIndex0 = -1;
						int finalIndex1 = -1;
						int finalIndex2 = -1;

						for (int refPart=0; refPart<asParts.size(); refPart++) {
							var index0 = asParts.get(refPart).mesh.materials.materials.get(mat).verticesBlock.vertices.indexOf(partsTris.get(refPart).get(i)[0]);
							var index1 = asParts.get(refPart).mesh.materials.materials.get(mat).verticesBlock.vertices.indexOf(partsTris.get(refPart).get(i)[1]);
							var index2 = asParts.get(refPart).mesh.materials.materials.get(mat).verticesBlock.vertices.indexOf(partsTris.get(refPart).get(i)[2]);
							var lastIndex0 = asParts.get(refPart).mesh.materials.materials.get(mat).verticesBlock.vertices.lastIndexOf(partsTris.get(refPart).get(i)[0]);
							var lastIndex1 = asParts.get(refPart).mesh.materials.materials.get(mat).verticesBlock.vertices.lastIndexOf(partsTris.get(refPart).get(i)[1]);
							var lastIndex2 = asParts.get(refPart).mesh.materials.materials.get(mat).verticesBlock.vertices.lastIndexOf(partsTris.get(refPart).get(i)[2]);

							if (index0 == lastIndex0) finalIndex0 = index0;
							if (index1 == lastIndex1) finalIndex1 = index1;
							if (index2 == lastIndex2) finalIndex2 = index2;
						}
						
						boolean move0 = false;
						boolean move1 = false;
						boolean move2 = false;
						
						for (int p2=0; p2<asParts.size(); p2++) {
							//temporarily build the triangle
							
							asParts.get(p2).mesh.materials.materials.get(mat).triangles.add( new Triangle(
									(finalIndex0 == -1 ? asParts.get(p2).mesh.materials.materials.get(mat).verticesBlock.vertices.indexOf(partsTris.get(p2).get(i)[0]) : finalIndex0),
									(finalIndex1 == -1 ? asParts.get(p2).mesh.materials.materials.get(mat).verticesBlock.vertices.indexOf(partsTris.get(p2).get(i)[1]) : finalIndex1),
									(finalIndex2 == -1 ? asParts.get(p2).mesh.materials.materials.get(mat).verticesBlock.vertices.indexOf(partsTris.get(p2).get(i)[2]) : finalIndex2)
								) );
							
							// old method for reference
//							asParts.get(p2).mesh.materials.materials.get(mat).triangles.add( new Triangle(
//								//INDICES SHOULD BE MOSTLY THE SAME FOR ALL PARTS HERE
//								(short)asParts.get(p2).mesh.materials.materials.get(mat).verticesBlock.vertices.lastIndexOf(partsTris.get(p2).get(i)[0]),
//								(short)asParts.get(p2).mesh.materials.materials.get(mat).verticesBlock.vertices.lastIndexOf(partsTris.get(p2).get(i)[1]),
//								(short)asParts.get(p2).mesh.materials.materials.get(mat).verticesBlock.vertices.lastIndexOf(partsTris.get(p2).get(i)[2])
//							) );
							
							if (	partsTris.get(p2).get(i)[0].positionEquals(partsTris.get(p2).get(i)[1])	){
								//vertex 1 is identical to vertex 0 on at least one part
								move0 = true;
							} else
							if (	partsTris.get(p2).get(i)[0].positionEquals(partsTris.get(p2).get(i)[2])	){
								//vertex 2 is identical to vertex 0 on at least one part
								move1 = true;
							} else
							if (	partsTris.get(p2).get(i)[1].positionEquals(partsTris.get(p2).get(i)[2])	){
								//vertex 2 is identical to vertex 1 on at least one part
								move2 = true;
							}
							
						}

						// why this exists and how the issue has been fixed :
						// triangle 102 (152) has move0, ends up with 127 210 209 with 210 and 209 in the same position
						// then triangle 103 gets fucked up, ends w/ 210 211 227 when it should have 209 211 227
						// gotta guess the index between 209 and 210 on a part where the triangle doesn't have two equal vertices

						if (move0) { // vert0 == vert1
							// 1. figure out the correct id
							short ID0=0, ID1=0, ID2=0;
							Vertex v0 = null, v1 = null, v2 = null;
							for (int p2=0; p2<asParts.size(); p2++) {
								if (	!partsTris.get(p2).get(i)[0].positionEquals(partsTris.get(p2).get(i)[1])	){
								// find a part where vertex 1 is different from vertex 0 and store its index
									ID0 = (short)asParts.get(p2).mesh.materials.materials.get(mat).verticesBlock.vertices.lastIndexOf(partsTris.get(p2).get(i)[0]);
									ID1 = (short)asParts.get(p2).mesh.materials.materials.get(mat).verticesBlock.vertices.lastIndexOf(partsTris.get(p2).get(i)[1]);
									ID2 = (short)asParts.get(p2).mesh.materials.materials.get(mat).verticesBlock.vertices.lastIndexOf(partsTris.get(p2).get(i)[2]);
//									System.out.println("move0 : triangle "+i+", taking ID from part "+asParts.get(p2).header.partName);

									// get a vertex in a triangle with non-zero surface to attempt to fix normals
									v0 = partsTris.get(p2).get(i)[0];
									v1 = partsTris.get(p2).get(i)[1];
									v2 = partsTris.get(p2).get(i)[2];
									break;
								}
							}
							
							// 2. change the id for vertex 0 on all parts
							for (int p2=0; p2<asParts.size(); p2++) {
								// assign the new vert id to the tri for each part
								asParts.get(p2).mesh.materials.materials.get(mat).triangles.get( i ).vert0 = ID0;
								asParts.get(p2).mesh.materials.materials.get(mat).triangles.get( i ).vert1 = ID1;
								asParts.get(p2).mesh.materials.materials.get(mat).triangles.get( i ).vert2 = ID2;

								//add the vertex							
								asParts.get(p2).mesh.materials.materials.get(mat).verticesBlock.vertices.add(new Vertex(partsTris.get(p2).get(i)[1]));

								//attempt to fix normals
								if (v0 != null && SAVE_fixAutosculptNormals && partsTris.get(p2).get(i)[0].positionEquals(partsTris.get(p2).get(i)[1])) {
									swapNormals.add(new Pair<>(asParts.get(p2).mesh.materials.materials.get(mat).verticesBlock.vertices.get(ID0), v0));
									swapNormals.add(new Pair<>(asParts.get(p2).mesh.materials.materials.get(mat).verticesBlock.vertices.get(ID1), v1));
									swapNormals.add(new Pair<>(asParts.get(p2).mesh.materials.materials.get(mat).verticesBlock.vertices.get(ID2), v2));
								}
							}
						} else

						if (move1) { // vert0 == vert2
							// 1. figure out the correct id
							short ID0=0, ID1=0, ID2=0;
							Vertex v0 = null, v1 = null, v2 = null;
							for (int p2=0; p2<asParts.size(); p2++) {
								if (	!partsTris.get(p2).get(i)[0].positionEquals(partsTris.get(p2).get(i)[2])	){
								// find a part where vertex 2 is different from vertex 0 and store its index
									ID0 = (short)asParts.get(p2).mesh.materials.materials.get(mat).verticesBlock.vertices.lastIndexOf(partsTris.get(p2).get(i)[0]);
									ID1 = (short)asParts.get(p2).mesh.materials.materials.get(mat).verticesBlock.vertices.lastIndexOf(partsTris.get(p2).get(i)[1]);
									ID2 = (short)asParts.get(p2).mesh.materials.materials.get(mat).verticesBlock.vertices.lastIndexOf(partsTris.get(p2).get(i)[2]);
//									System.out.println("move1 : triangle "+i+", taking ID from part "+asParts.get(p2).header.partName);

									// get a vertex in a triangle with non-zero surface to attempt to fix normals
									v0 = partsTris.get(p2).get(i)[0];
									v1 = partsTris.get(p2).get(i)[1];
									v2 = partsTris.get(p2).get(i)[2];
									break;
								}
							}
							
							// 2. change the id for vertex 0 on all parts
							for (int p2=0; p2<asParts.size(); p2++) {
								// assign the new vert id to the tri for each part
								asParts.get(p2).mesh.materials.materials.get(mat).triangles.get( i ).vert0 = ID0;
								asParts.get(p2).mesh.materials.materials.get(mat).triangles.get( i ).vert1 = ID1;
								asParts.get(p2).mesh.materials.materials.get(mat).triangles.get( i ).vert2 = ID2;
								
								//add the vertex							
								asParts.get(p2).mesh.materials.materials.get(mat).verticesBlock.vertices.add(new Vertex(partsTris.get(p2).get(i)[2]));

								//attempt to fix normals
								if (v0 != null && SAVE_fixAutosculptNormals && partsTris.get(p2).get(i)[0].positionEquals(partsTris.get(p2).get(i)[2])) {
									swapNormals.add(new Pair<>(asParts.get(p2).mesh.materials.materials.get(mat).verticesBlock.vertices.get(ID0), v0));
									swapNormals.add(new Pair<>(asParts.get(p2).mesh.materials.materials.get(mat).verticesBlock.vertices.get(ID1), v1));
									swapNormals.add(new Pair<>(asParts.get(p2).mesh.materials.materials.get(mat).verticesBlock.vertices.get(ID2), v2));
								}
							}
						} else

						if (move2) { // vert1 == vert2
							// 1. figure out the correct id
							short ID0=0, ID1=0, ID2=0;
							Vertex v0 = null, v1 = null, v2 = null;
							for (int p2=0; p2<asParts.size(); p2++) {
								if (	!partsTris.get(p2).get(i)[1].positionEquals(partsTris.get(p2).get(i)[2])	){
								// find a part where vertex 2 is different from vertex 1 and store its index
									ID0 = (short)asParts.get(p2).mesh.materials.materials.get(mat).verticesBlock.vertices.lastIndexOf(partsTris.get(p2).get(i)[0]);
									ID1 = (short)asParts.get(p2).mesh.materials.materials.get(mat).verticesBlock.vertices.lastIndexOf(partsTris.get(p2).get(i)[1]);
									ID2 = (short)asParts.get(p2).mesh.materials.materials.get(mat).verticesBlock.vertices.lastIndexOf(partsTris.get(p2).get(i)[2]);
//									System.out.println("move2 : triangle "+i+", taking ID from part "+asParts.get(p2).header.partName);

									// get a vertex in a triangle with non-zero surface to attempt to fix normals
									v0 = partsTris.get(p2).get(i)[0];
									v1 = partsTris.get(p2).get(i)[1];
									v2 = partsTris.get(p2).get(i)[2];
									break;
								}
							}
							
							// 2. change the id for vertex 0 on all parts
							for (int p2=0; p2<asParts.size(); p2++) {
								// assign the new vert id to the tri for each part
								asParts.get(p2).mesh.materials.materials.get(mat).triangles.get( i ).vert0 = ID0;
								asParts.get(p2).mesh.materials.materials.get(mat).triangles.get( i ).vert1 = ID1;
								asParts.get(p2).mesh.materials.materials.get(mat).triangles.get( i ).vert2 = ID2;
								
								//add the vertex							
								asParts.get(p2).mesh.materials.materials.get(mat).verticesBlock.vertices.add(new Vertex(partsTris.get(p2).get(i)[2]));

								//attempt to fix normals
								if (v0 != null && SAVE_fixAutosculptNormals && partsTris.get(p2).get(i)[1].positionEquals(partsTris.get(p2).get(i)[2])) {
									swapNormals.add(new Pair<>(asParts.get(p2).mesh.materials.materials.get(mat).verticesBlock.vertices.get(ID0), v0));
									swapNormals.add(new Pair<>(asParts.get(p2).mesh.materials.materials.get(mat).verticesBlock.vertices.get(ID1), v1));
									swapNormals.add(new Pair<>(asParts.get(p2).mesh.materials.materials.get(mat).verticesBlock.vertices.get(ID2), v2));
								}
							}
						} 
						
//						else if (p.header.partName.contains("KIT06_BUMPER_FRONT_A")) System.out.println("triangle "+i+", nothing detected (verts : "
//								+ "\n"+partsTris.get(0).get(i)[0].toString()
//								+ "\n"+partsTris.get(0).get(i)[1].toString()
//								+ "\n"+partsTris.get(0).get(i)[2].toString());
						
					}
				}
			}//loop on materials
			
			for (var pair : swapNormals) {
				if (pair.getKey().hasColor() && pair.getValue().hasColor()) {
					pair.getKey().color[R] = pair.getValue().color[R];
					pair.getKey().color[G] = pair.getValue().color[G];
					pair.getKey().color[B] = pair.getValue().color[B];
					pair.getKey().color[A] = pair.getValue().color[A];
				}
				if (pair.getKey().hasNormals() && pair.getValue().hasNormals()) {
					pair.getKey().norm[X] = pair.getValue().norm[X];
					pair.getKey().norm[Y] = pair.getValue().norm[Y];
					pair.getKey().norm[Z] = pair.getValue().norm[Z];
//					pair.getKey().norm[W] = pair.getValue().norm[W];
				}
				if (pair.getKey().hasTangents() && pair.getValue().hasTangents()) {
					pair.getKey().tan[X] = pair.getValue().tan[X];
					pair.getKey().tan[Y] = pair.getValue().tan[Y];
					pair.getKey().tan[Z] = pair.getValue().tan[Z];
					pair.getKey().tan[W] = pair.getValue().tan[W];
				}
			}
			
			if (invalidateVertsGlobal) {
				//compute necessary stuff again
				for (var p2 : asParts) {
		    		p2.mesh.verticesBlocks.clear();
		    		p2.mesh.triangles.triangles.clear();
		    		for (var m :p2.mesh.materials.materials) {
		    			p2.mesh.verticesBlocks.add(m.verticesBlock);
		    			p2.mesh.triangles.triangles.addAll(m.triangles);
					}
		        	p2.header.NumPolys = p2.mesh.triangles.triangles.size();
		        	p2.mesh.info.numTriangles = p2.mesh.triangles.triangles.size();
		        	int triVertI = 0;
		        	p2.mesh.info.numVertices = 0;
		        	for (var vb : p2.mesh.verticesBlocks) p2.mesh.info.numVertices += vb.vertices.size();
		        	for (var m : p2.mesh.materials.materials) {
		        		m.IndexData = triVertI; //actually concerns triangles
		        		m.ReducedIndexData = m.IndexData + m.triangles.size()*3;
		        		m.NumIndices = m.ReducedIndexData - m.IndexData;
		        		triVertI = m.ReducedIndexData;
		        		m.SizeofVertexData = m.verticesBlock.vertices.size()*m.shader.vertexFormat_PC.getLength();
		            }
		        	p2.rebuildSubBlocks();
//    		        	System.out.println(p2.header.partName+" fixed : "+p2.mesh.info.numTriangles+" tris, "+p2.mesh.info.numVertices+" verts.");
				}
			}
		}
	}
	
	private void checkModel() {
		/*
		 * CHECKS TO BE PERFORMED
		 * 
		   vertex bounds
		 * oob carskin uv ?
		   lod D existence only for kit00
		   no lod E and lod D other than kit00
		   lod D materials
		   lod D polycount
		 - lod A polycount (for 54k crash without wheels and model quality below 16k without wheels)
		   window textures (F/R/L/R/DEFROSTER)
		   wrong carskin (the one looking red) CARSKIN & DiffuseSwatch
		   exhaust fx mpoints for each muffler found either on the muffler or on tips
		   license plate mpoint on each bumper
		   common mpoints on base (incl spoiler, engine fx, others)
		   brakes existence and brake discs transparency
		   driver existence
		   brake front marker existence
		   nothing trying to be transparent on wheels
		 * 
		 */
		try {
			System.out.println("Checking model...");
			int lodDPartsFound = 0;
			int lodDTris = 0;
			boolean hasFrontBrakes = false;
			boolean hasRearBrakes = false;
			boolean hasFrontDiscs = false;
			boolean hasRearDiscs = false;
			boolean hasDriver = false;
			boolean brakeMarker = false;
			HashMap<String,Integer> lodATris = new HashMap<>();
			for (var p : parts) {
				char char0 = p.part.charAt(p.part.length()-2);
				char char1 = p.part.charAt(p.part.length()-1);
				checkVertexBounds(p);
				if (isUC()) {
					//UC
					if (char0 != 'T' && "E".equals(p.lod)) System.out.println("Useless lod E part: "+p.name+"; lod E is unused in Undercover!");
					if (char0 != 'T' && "D".equals(p.lod)) {
						if (!"KIT00".equals(p.kit)) System.out.println("Useless non-KIT00 lod D part: "+p.name+"; UC only loads KIT00 lod D.");
						else {
							if (((char0 != '0' && char0 != '1' && char0 != '2' && char0 != '3' && char0 != '4' && //numbered parts such as exhausts except _00
								char0 != '5' && char0 != '6' && char0 != '7' && char0 != '8' && char0 != '9') ||
								(char0 == '0' && char1 == '0')) && 
								!p.part.equals("SPOILER_LIP") && !p.part.equals("SPOILER_DRAG") && !p.part.equals("SPOILER_EVO") ){
								lodDPartsFound++;
								lodDTris += p.header.NumPolys;
							}
						}
					}
				} else {
					//other games
					if (char0 != 'T' && "E".equals(p.lod)) {
						if (!"KIT00".equals(p.kit)) {} 
						else if (((char0 != '0' && char0 != '1' && char0 != '2' && char0 != '3' && char0 != '4' && //numbered parts such as exhausts except _00
							char0 != '5' && char0 != '6' && char0 != '7' && char0 != '8' && char0 != '9') ||
							(char0 == '0' && char1 == '0')) && 
							!p.part.equals("SPOILER_LIP") && !p.part.equals("SPOILER_DRAG") && !p.part.equals("SPOILER_EVO") ){
							lodDPartsFound++;
							lodDTris += p.header.NumPolys;
						}
					}
				}
				if ("A".equals(p.lod)) {
					if ( char0 != 'T' && //AS morph target
						((char0 != '0' && char0 != '1' && char0 != '2' && char0 != '3' && char0 != '4' && //numbered parts such as exhausts except _00
						char0 != '5' && char0 != '6' && char0 != '7' && char0 != '8' && char0 != '9') ||
						(char0 == '0' && char1 == '0')) && 
						!p.part.equals("SPOILER_LIP") && !p.part.equals("SPOILER_DRAG") && !p.part.equals("SPOILER_EVO") && !p.part.contains("WHEEL")) {
						if (lodATris.get(p.kit) != null) {
							lodATris.put(p.kit, lodATris.get(p.kit)+p.header.NumPolys);
						} else {
							lodATris.put(p.kit, p.header.NumPolys);
						}
					}
				}
				if ("BUMPER_REAR".equals(p.part) && char0 != 'T') {
					boolean plate = false;
					if (p.mpoints != null) for (var mp : p.mpoints.mpoints) {
						if (mp.nameHash == Hash.findBIN("LICENSE_PLATE_REAR")) plate = true;
					}
					if (!plate) System.out.println("Missing license plate marker on "+p.name+".");
				}
				if (("MUFFLER".equals(p.part) || "EXHAUST".equals(p.part)) && char0 != 'T') {
					Part ETL = null, ETR = null, ETC = null;
					for (var p2 : parts) {
						if ((p.kit+"_EXHAUST_TIPS_LEFT_"+p.lod).equals(p2.name)) ETL = p2;
						if ((p.kit+"_EXHAUST_TIPS_RIGHT_"+p.lod).equals(p2.name)) ETR = p2;
						if ((p.kit+"_EXHAUST_TIPS_CENTER_"+p.lod).equals(p2.name)) ETC = p2;
					}
					if (isUC() && (p.mpoints == null ||
						(ETL != null && ETR != null && (ETR.mpoints == null || ETL.mpoints == null)) ||
						(ETC != null && ETC.mpoints == null) ||
						(ETL != null && ETL.mpoints == null) ||
						(ETR != null && ETR.mpoints == null)) ) 
						System.out.println("Missing EXHAUST_FX marker(s) on "+p.name+" or associated tips.");
				}
				if ("BRAKE_FRONT".equals(p.part)) hasFrontBrakes = true;
				if ("BRAKE_REAR".equals(p.part)) hasRearBrakes = true;
				if ("BRAKEROTOR_FRONT".equals(p.part)) hasFrontDiscs = true;
				if ("BRAKEROTOR_REAR".equals(p.part)) hasRearDiscs = true;
				if ("DRIVER".equals(p.part)) hasDriver = true;
				if (p.part.contains("WHEEL") && p.mpoints != null) brakeMarker = true;
				if ("BASE".equals(p.part)) {
					boolean hasDriverMP = false;
					boolean hasSpoiler = false;
					boolean hasEngineFX = false;
					if (p.mpoints != null) for (var mp : p.mpoints.mpoints) {
						if (mp.nameHash == Hash.findBIN("DRIVER_POSITION")) hasDriverMP = true;
						if (mp.nameHash == Hash.findBIN("SPOILER")) hasSpoiler = true;
						if (mp.nameHash == Hash.findBIN("ENGINE_FX")) hasEngineFX = true;
					}
					if (!hasDriverMP) System.out.println("No DRIVER_POSITION marker found on "+p.name+".");
					if (!hasSpoiler) System.out.println("No SPOILER marker found on "+p.name+".");
					if (!hasEngineFX) System.out.println("No ENGINE_FX marker found on "+p.name+".");
				}
				
				boolean hasWindowF = false;
				boolean hasWindowFL = false;
				boolean hasWindowFR = false;
				boolean hasWindowR = false;
				boolean hasWindowRL = false;
				boolean hasWindowRR = false;
				boolean hasDefroster = false;
				if (char0 != 'T') for (var m : p.mesh.materials.materials) {
					if (m.TextureHashes.contains(Hash.findBIN("WINDOW_FRONT"))) hasWindowF = true;
					if (m.TextureHashes.contains(Hash.findBIN("WINDOW_LEFT_FRONT"))) hasWindowFL = true;
					if (m.TextureHashes.contains(Hash.findBIN("WINDOW_RIGHT_FRONT"))) hasWindowFR = true;
					if (m.TextureHashes.contains(Hash.findBIN("WINDOW_REAR"))) hasWindowR = true;
					if (m.TextureHashes.contains(Hash.findBIN("WINDOW_LEFT_REAR"))) hasWindowRL = true;
					if (m.TextureHashes.contains(Hash.findBIN("WINDOW_RIGHT_REAR"))) hasWindowRR = true;
					if (m.TextureHashes.contains(Hash.findBIN("REAR_DEFROSTER"))) hasDefroster = true;
					
					if (m.materialLighting == Hash.findBIN("CARSKIN") && m.shader.equals(Shader.get("DiffuseSwatch"))) 
						System.out.printf("Wrong carskin material found on %s! Please use DiffuseNormalSwatch (car_nm_v_s) instead of DiffuseSwatch (car_v).\n",p.name);
	
					if (m.materialLighting == Hash.findBIN("BRAKEDISC") && m.shader.equals(Shader.get("Diffuse")))
						System.out.println("Opaque brake disc "+p.name+"; use DiffuseAlpha to fix.");
					
					if ((("D".equals(p.lod) && isUC()) //|| "E".equals(p.lod) && !isUC()
							) && (m.materialLighting == Hash.findBIN("MAGSILVER") ||
							m.materialLighting == Hash.findBIN("BRAKELIGHTGLASS") ||
							m.materialLighting == Hash.findBIN("BRAKELIGHTGLASSRED") ||
							m.materialLighting == Hash.findBIN("DECAL") ||
							m.materialLighting == Hash.findBIN("DOORLINE") ||
							m.materialLighting == Hash.findBIN("MAGCHROME") ||
							m.materialLighting == Hash.findBIN("MAGLIP") ||
							m.materialLighting == Hash.findBIN("REGPAINTBLACK"))) {
							System.out.printf("%s found on %s; please use 'simple' materials for lowest LOD parts.\n", Hash.getBIN(m.materialLighting), p.name);
					}
					
					if (p.part.contains("WHEEL") && (m.shader.equals(Shader.get("DiffuseAlpha")) || 
							m.shader.equals(Shader.get("DiffuseNormalAlpha")))) {
						System.out.printf("Transparent shader usage found on %s; wheels do not support transparency!\n", p.name);
					}
				}
				if (char0 != 'T' && !"D".equals(p.lod) && !"E".equals(p.lod) && p.name.contains("WINDOW")) {
					switch (p.part) {
					case "WINDOW_FRONT":
						if (!hasWindowF) System.out.println("No/wrong window texture on "+p.name+"; should be WINDOW_FRONT.");
						break;
					case "WINDOW_FRONT_LEFT":
						if (!hasWindowFL) System.out.println("No/wrong window texture on "+p.name+"; should be WINDOW_LEFT_FRONT.");
						break;
					case "WINDOW_FRONT_RIGHT":
						if (!hasWindowFR) System.out.println("No/wrong window texture on "+p.name+"; should be WINDOW_RIGHT_FRONT.");
						break;
					case "WINDOW_REAR":
						if (!hasWindowR) System.out.println("No/wrong window texture on "+p.name+"; should be WINDOW_REAR.");
						if (!hasDefroster) System.out.println("Missing defroster on "+p.name+".");
						break;
					case "WINDOW_REAR_LEFT":
						if (!hasWindowRL) System.out.println("No/wrong window texture on "+p.name+"; should be WINDOW_LEFT_REAR.");
						break;
					case "WINDOW_REAR_RIGHT":
						if (!hasWindowRR) System.out.println("No/wrong window texture on "+p.name+"; should be WINDOW_RIGHT_REAR.");
						break;
					}
				}
	
			}
	
			if (!brakeMarker) System.out.println("Your car doesn't have the BRAKE_FRONT marker to position brakes relatively to wheels!");
			if (!hasFrontBrakes) System.out.println("Your car doesn't have front brakes!");
			if (!hasFrontDiscs) System.out.println("Your car doesn't have front brake rotors!");
			if (!hasRearBrakes) System.out.println("Your car doesn't have rear brakes!");
			if (!hasRearDiscs) System.out.println("Your car doesn't have rear brake rotors!");
			if (!hasDriver) System.out.println("Your car doesn't have a driver!");
			if (lodDPartsFound == 0) System.out.println(isUC() ? "No lod D found!" : "No lod E found!");
			if (lodDPartsFound > 1) System.out.println("Several lod "+(isUC()?"D":"E")+" parts found, please check how your model's LOD looks ingame!");
			if (lodDTris > 3000) System.out.println("High lod "+(isUC()?"D":"E")+" polycount ("+lodDTris+" triangles), please reduce it! Vanilla models are around 1500 triangles.");
			for (var e : lodATris.entrySet()) {
				if (e.getKey() != null && e.getKey().equals("KIT00") && e.getValue() < 16000) System.out.println("Your model is low-poly for the game's standards.");
				if (e.getValue() != null && e.getValue() > 50000) System.out.printf("Your model is high-poly (%s triangles on %s), make sure no customization combination crashes the game.\n",e.getValue().toString(), e.getKey());
				// quite inaccurate as it doesn't take into account the parts loaded by default from other kits, this would need a cross check from dbmodelparts.
			}
		} catch (Exception e) {
			System.out.println("Error checking model: "+e.getMessage());
			e.printStackTrace();
		}
	}

	public boolean isUC() {
		return isUC(platform);
	}
	public static boolean isUC(Platform platform) {
		return platform == Platform.PC || platform == Platform.X360 || platform == Platform.PS3;
	}
	
	public static void checkVertexBounds(Part p) {
		boolean posOOB = false;
		boolean UVOOB = false;
		for (var m : p.mesh.materials.materials) {
			var vf = m.verticesBlock.vertexFormat;
			if (vf != null) for (var v : m.verticesBlock.vertices) {
				if (v.pos[X] > vf.positionMax || v.pos[Y] > vf.positionMax || v.pos[Z] > vf.positionMax || 
					v.pos[X] < vf.positionMin || v.pos[X] < vf.positionMin || v.pos[X] < vf.positionMin) posOOB = true;
				for (int i=0; i<v.numTexChannels(); i++) {
					if (v.tex[i][U] > vf.texcoordMax || v.tex[i][V] > vf.texcoordMax || v.tex[i][U] < vf.texcoordMin || v.tex[i][V] < vf.texcoordMin) UVOOB = true;
				}
			} else {
//				System.out.println("Warning : null vertex format on part "+p.name+" material "+m.uniqueName+" ! This shouldn't happen, something may be wrong with the material config !");
			}
		}
		if (posOOB) System.out.println("Warning : one or multiple vertices are too far away from the origin on part "+p.name+" ! Please keep X, Y and Z between -10 and +10.");
		if (UVOOB) System.out.println("Warning : one or multiple UV summits are too far away from the origin on part "+p.name+" ! Please keep U and V between -32 and +32.");
	}

	public static Pair<String,String> findBlockAndNameInGeomOrTPK(ByteBuffer bb) {
//		var beginning = bb.position()-8; //beginning of the parent bin block, header included
		var id = bb.getInt();
//		var blockEnd = bb.getInt() + bb.position();
		if (id == BlockType.Geometry.getKey()) {
			int length;
			while (bb.getInt() != BlockType.Geom_Header.getKey()) {
				length = bb.getInt();
				bb.position(length + bb.position());
			} //skip to the header
			bb.getInt();
			while (bb.getInt() != BlockType.Geom_Info.getKey()) {
				length = bb.getInt();
				bb.position(length + bb.position());
			} //then to the info block
			
			var infoStart = bb.position() - 4; //before header
			bb.position(infoStart+24); //skip block size and data
			var filename = Utils.readString(bb);
			bb.position(infoStart+80);
			var blockname = Utils.readString(bb);
//			bb.position(beginning);
//			System.out.println(blockname + " " +filename);
			return new Pair<>(blockname, filename);
			
		} else if (id == BlockType.TPK.getKey()) {
			int length;
			while (bb.getInt() != BlockType.TPK_Header.getKey()) {
				length = bb.getInt();
				bb.position(length + bb.position());
			} //skip to the header
			bb.getInt();
			while (bb.getInt() != BlockType.TPK_Info.getKey()) {
				length = bb.getInt();
				bb.position(length + bb.position());
			} //then to the info block

			var infoStart = bb.position() - 4; //before header
			bb.position(infoStart+12); //skip block size and data
			var blockname = Utils.readString(bb);
			bb.position(infoStart+40);
			var filename = Utils.readString(bb);
//			bb.position(beginning);
//			System.out.println(blockname + " " +filename);
			return new Pair<>(blockname, filename);
		}
		return null;
	}

	public void changePlatform(Platform plat) {
		if (plat == Platform.PS3) throw new RuntimeException("PS3 saving not implemented.");

		platform = plat;
		geomHeader.geomInfo.setPlatform(plat);
		for (var p : parts) {
			p.header.setPlatform(plat);
			p.mesh.changePlatform(plat);
			
			p.texusage.texusage.clear();
			if (isUC()) p.mesh.shaders.shaders.clear();
	
			for (var m : p.mesh.materials.materials) {
				if (isUC()) {
					if (!p.mesh.shaders.shaders.contains(m.shader.getKey())) p.mesh.shaders.shaders.add(m.shader.getKey());
					m.mMaterialIndex = (byte) p.mesh.shaders.shaders.indexOf(m.shader.getKey());
					
					for (int i=0; i<m.TextureHashes.size() && i<m.textureUsages.size(); i++) 
						if (!p.texusage.texusage.contains(new Pair<>(m.TextureHashes.get(i),m.textureUsages.get(i).getKey())))
							p.texusage.texusage.add(new Pair<>(m.TextureHashes.get(i),m.textureUsages.get(i).getKey()));
					
					m.textureIDs.clear();
					for (int i=0; i<m.TextureHashes.size() && i<m.textureUsages.size(); i++)
						m.textureIDs.add((byte) p.texusage.texusage.indexOf(new Pair<>(m.TextureHashes.get(i),m.textureUsages.get(i).getKey())));
						
				} else {
					

					var oldTextureHashes = m.TextureHashes;
					m.TextureHashes = new ArrayList<>();
					for (int i=0; i<((Shader.Legacy)m.shader).texusages.size(); i++) m.TextureHashes.add(0);
					
					for (int i=0; i<oldTextureHashes.size() && i<m.textureUsages.size(); i++) {
						if (((Shader.Legacy)m.shader).texusages.contains(m.textureUsages.get(i))) {
							m.TextureHashes.set(((Shader.Legacy)m.shader).texusages.indexOf(m.textureUsages.get(i)), oldTextureHashes.get(i));
						}
					}
					m.textureUsages = new ArrayList<>(((Shader.Legacy)m.shader).texusages);
					for (int i=m.TextureHashes.size()-1; i>=0; i--) {
						if (m.TextureHashes.get(i) == 0) {
							m.TextureHashes.remove(i);
							m.textureUsages.remove(i);
						}
						else break;
					}
					
					for (int i=0; i<m.TextureHashes.size(); i++) 
						if (!p.texusage.texusage.contains(new Pair<>(m.TextureHashes.get(i),0)))
							p.texusage.texusage.add(new Pair<>(m.TextureHashes.get(i),0));
	
					m.textureIDs.clear();
					for (int i=0; i<m.TextureHashes.size() && i<m.textureUsages.size(); i++)
						m.textureIDs.add((byte) p.texusage.texusage.indexOf(new Pair<>(m.TextureHashes.get(i),0)));
	
				}
			}
		}
		
	}
}

class RenderPriority{
	String partName = "";
	ArrayList<Pair<Material,Integer>> values = new ArrayList<>();
}

class ReplaceInStream{
	String file;
	boolean needsCompiling;
	int binBlockIndex;
	byte[] blockData;
	
	/**
	 * @param file
	 * @param needsCompiling
	 * @param binBlockIndex
	 */
	public ReplaceInStream(String file) {
		super();
		this.file = file;
		this.needsCompiling = true;
	}
	public ReplaceInStream(byte[] arr) {
		super();
		this.blockData = arr;
		this.needsCompiling = false;
	}
}