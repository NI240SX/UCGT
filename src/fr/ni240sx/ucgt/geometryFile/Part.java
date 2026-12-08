package fr.ni240sx.ucgt.geometryFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;

import fr.ni240sx.ucgt.compression.Compression;
import fr.ni240sx.ucgt.geometryFile.part.*;
import fr.ni240sx.ucgt.shared.Block;
import fr.ni240sx.ucgt.shared.BlockType;
import fr.ni240sx.ucgt.shared.Hash;

import static fr.ni240sx.ucgt.geometryFile.part.mesh.Vertex.*;


public class Part implements Block {

	@Override
	public BlockType getBlockID() {return BlockType.Part;}
	
	public int decompressedLength;
	public int compressedLength;
	
	public byte[] compressedData;
	
	public ArrayList<Block> subBlocks = new ArrayList<>();
	
	public PartHeader header;
	public TexUsage texusage;
	public Strings strings;
	public MaterialLightingParams shaderlist;
	public MPoints mpoints;
	public Mesh mesh;
	public AutosculptLinking asLinking;
	public AutosculptZones asZones;
	
	public String kit;
	public String part;
	public String lod;
	public String name;
	
	public boolean isShallowCopy = false;
	
	public Part(ByteBuffer in) throws Exception {
		
		in.order(ByteOrder.LITTLE_ENDIAN);
		var blockLength = in.getInt();
		var blockStart = in.position();
		Block block = null;
		
		while((in.position() < blockStart+blockLength)) {
			try {
				if ((block = Block.read(in)) != null) subBlocks.add(block);
			} catch (Exception e) {
				@SuppressWarnings("hiding")
				String name = "";
				for (var b : subBlocks) if (b.getBlockID() == BlockType.Part_Header) name = ((PartHeader)b).partName;
				System.out.println("Error reading part "+name+" at "+in.position()+": "+e.getMessage());
				if (block != null) System.out.println("Last successfully read part sub-block: "+block.getClass().getSimpleName());
				e.printStackTrace();
				break;
			}
		}
		
		// SUB-BLOCKS PRE-TREATMENT TO REFERENCE THEM ALL
		// if there's more than one block only the last one is taken into account
		for (var b : subBlocks) {
			switch (b.getBlockID()) {
			case Part_Header:
				header = (PartHeader) b;
				break;
			case Part_TexUsage:
				texusage = (TexUsage) b;
				break;
			case Part_Strings:
				strings = (Strings) b;
				break;
			case Part_MaterialLightingList:
				shaderlist = (MaterialLightingParams) b;
				break;
			case Part_MPoints:
				mpoints = (MPoints) b;
				break;
			case Part_Mesh:
				mesh = (Mesh) b;
				break;
			case Part_HashAssign:
				break;
			case Part_HashList:
				break;
			case Part_AutosculptLinking:
				asLinking = (AutosculptLinking) b;
				break;
			case Part_AutosculptZones:
				asZones = (AutosculptZones) b;
				break;
			default:
				break;
			}
		}
		if (header == null) throw new Exception("Part header could not be found!");
//		if (header != null) {
//			if (new Hash(header.partName).binHash != partKey) System.out.println("WARNING : incorrect part name "+header.partName);
//			
//			findKitLodPart("");
//		}
	}
	
	public void findName(String carname) {
		if (header != null) {
			if (carname == null) carname = Geometry.UNDETERMINED_CARNAME;
			if (carname.isBlank() || carname.equals(Geometry.UNDETERMINED_CARNAME)) name = header.partName;
			else name = header.partName.replace(carname+"_", "");
			findKitLodPart(carname);
		}
	}


	@SuppressWarnings("unused")
	public void findKitLodPart(String carname) {
		if (carname == null) carname = Geometry.UNDETERMINED_CARNAME;
		try {
			kit = header.partName.replaceFirst(carname+"_","").split("_")[0];
			if (header.partName.split("_")[header.partName.split("_").length-1].length() == 1) lod = header.partName.split("_")[header.partName.split("_").length-1];
			else if (header.partName.split("_").length > 2 && header.partName.split("_")[header.partName.split("_").length-1].length() == 2 && header.partName.split("_")[header.partName.split("_").length-2].length() == 2) 
				lod = header.partName.split("_")[header.partName.split("_").length-2] + "_" + header.partName.split("_")[header.partName.split("_").length-1];
			else lod = "";
			
			part = header.partName.replaceFirst(carname+"_", "").replaceFirst(kit+"_", "").replaceFirst("(?s)(.*)_"+lod, "$1");
			if (part.length() == lod.length()) {
				part = kit;
				kit = null;
			}
			if (lod.length()==0) lod = null;
//			
//			
//			kit = "KIT" + header.partName.split("_KIT")[1].split("_")[0];
//
//	//			String s = header.partName.split("_")[header.partName.split("_").length-2];
//	//			if (s.length() == 2 && s.charAt(0) == 'T') autosculptZone = Byte.parseByte(s.substring(1));
//			part = header.partName.split(kit+"_")[1].substring(0, header.partName.split(kit+"_")[1].length()-2) /*.replace("_T"+autosculptZone, "")*/;
//	//			if (autosculptZone == -1) 
//	//				System.out.println("Kit : "+kit+", part : "+part+", lod : "+lod);
//	//			else System.out.println("Kit : "+kit+", part : "+part+", autosculpt : T"+autosculptZone+", lod : "+lod);
		} catch (Exception e) {
////			System.out.println("Could not read part kit : "+header.partName);
////			kit = "";
//			try {
//				lod = header.partName.split("_")[header.partName.split("_").length-1];
//				part = header.partName.replaceFirst(carname+"_","").substring(0, header.partName.replaceFirst(carname+"_","").length()-lod.length()-1);
//			} catch (Exception e2) {
////				System.out.println("Could not read part lod : "+header.partName);
////				lod = "";
//				part = header.partName.replaceFirst(carname+"_","");
//			}
		}
	}
	

	public Part(String carname, String substring, Platform plat) {

		if (carname == null) carname = Geometry.UNDETERMINED_CARNAME;
		if (carname.isBlank() || carname.equals(Geometry.UNDETERMINED_CARNAME)) this.header = new PartHeader(substring, plat);
		else this.header = new PartHeader(carname+"_"+substring, plat);
		this.texusage = new TexUsage();
		this.strings = new Strings();
		this.shaderlist = new MaterialLightingParams();
		this.mesh = new Mesh(plat);
		
		findKitLodPart(carname);
		this.name = substring;
	}


	public Part(Part p, String carname, String substring) {
		if (carname == null) carname = Geometry.UNDETERMINED_CARNAME;
		// no need to be a deep copy (this is used for generated LODs), only the header changes
		this.isShallowCopy = true;
		this.header = new PartHeader(p.header, carname+"_"+substring);
		this.texusage = p.texusage;
		this.strings = p.strings;
		this.shaderlist = p.shaderlist;
		this.mpoints = p.mpoints;
		this.mesh = p.mesh;
		this.asLinking = p.asLinking;
		this.asZones = p.asZones;

		findKitLodPart(carname);
		this.name = substring;
		
		this.rebuildSubBlocks();
	}

	/**
	 * Creates a part with the specified name and adds it to the Geometry.
	 * This also assigns markers and autosculpt links with the corresponding tempPartName.
	 * @param geom
	 * @param SectionName
	 */
	public Part(Geometry geom, String partname) {
		this(geom.carname, partname.toUpperCase(), geom.platform);
		geom.parts.add(this);

		if (!geom.renameParts.isEmpty()) {
//			System.out.println("parts to rename present :");
//			for (var k : renameParts.keySet()) {
//				System.out.println(k+" : "+renameParts.get(k));
//			}
			for (var r : geom.renameParts) if (name.contains(r.getKey())) {
				System.out.print("Renaming part "+name);
				rename(geom.carname, header.partName.replace(r.getKey(), r.getValue()));
				System.out.println(" to "+name);
			}
		}
		
		
		
//		if (name.contains("LIGHT") || name.contains("BUMPER")) System.out.println("Creating part "+name);
		for (var mp : geom.mpointsAll) for (var n : mp.tempPartNames) if (name.contains(n)) { // binding mpoints read from config, if existing
//			if (name.contains("LIGHT") || name.contains("BUMPER")) System.out.println("Binding marker "+mp.uniqueName);
			if (this.mpoints == null) this.mpoints = new MPoints();
			this.mpoints.mpoints.add(mp);
//			mp.part = curPart;
//			mp.parts.add(curPart);
		}
		
		for (var asl : geom.asLinking) if (asl.tempPartName.equals(name)) { // binding autosculpt linking data read from ini
			this.asLinking = asl;
			break;
		}	}

	/**
	 * Rename this part
	 * @param carname the car or group name, if applicable
	 * @param newName the new part name
	 */
	public void rename(String carname, String newName) {
		header.partName = newName;
		header.binKey = Hash.findBIN(header.partName);
		findName(carname);
	}

	@Override
	public byte[] save(int currentPosition) throws IOException, InterruptedException {
		var out = new ByteArrayOutputStream();

		var buf = ByteBuffer.wrap(new byte[8]);
		buf.order(ByteOrder.LITTLE_ENDIAN);
		buf.putInt(getBlockID().getKey());
		buf.putInt(-1); //length for later

		out.write(buf.array());
		
		if (shaderlist != null && shaderlist.shaders.size() == 0) subBlocks.remove(shaderlist);
		
		for (var b : subBlocks) {
			if (b != null) out.write(b.save(currentPosition + out.size()));
		}

		buf = ByteBuffer.wrap(new byte[4]);
		buf.order(ByteOrder.LITTLE_ENDIAN);
		buf.putInt(out.size()-8);

		var arr = out.toByteArray();
		arr[4] = buf.array()[0];
		arr[5] = buf.array()[1];
		arr[6] = buf.array()[2];
		arr[7] = buf.array()[3]; //writes the correct size
		
		return arr;
	}
	
	public void precompress(Geometry geom) throws IOException, InterruptedException {
		
		var partBytes = this.save(0);
		decompressedLength = partBytes.length;
		
		compressedData  = Compression.compress(partBytes, geom.defaultCompressionType, geom.defaultCompressionLevel);
		compressedLength = compressedData.length + 24;
	}
	
	public void rebuildSubBlocks() {
		subBlocks.clear();
		subBlocks.add(header);
		subBlocks.add(texusage);
		subBlocks.add(strings);
		subBlocks.add(shaderlist);
		if (mpoints != null) subBlocks.add(mpoints);
		subBlocks.add(mesh);
		if (asLinking != null) subBlocks.add(asLinking);
		if (asZones != null) subBlocks.add(asZones);
		
		mesh.rebuildSubBlocks();
	}
	
	public void computeBounds() {
		this.header.boundsXmax = Float.NEGATIVE_INFINITY;
		this.header.boundsYmax = Float.NEGATIVE_INFINITY;
		this.header.boundsZmax = Float.NEGATIVE_INFINITY;
		this.header.boundsXmin = Float.POSITIVE_INFINITY;
		this.header.boundsYmin = Float.POSITIVE_INFINITY;
		this.header.boundsZmin = Float.POSITIVE_INFINITY;
		for (var vb : this.mesh.verticesBlocks) for (var v : vb.vertices) {
			if (v.pos[X] > header.boundsXmax) header.boundsXmax = v.pos[X];
			if (v.pos[Y] > header.boundsYmax) header.boundsYmax = v.pos[Y];
			if (v.pos[Z] > header.boundsZmax) header.boundsZmax = v.pos[Z];
			if (v.pos[X] < header.boundsXmin) header.boundsXmin = v.pos[X];
			if (v.pos[Y] < header.boundsYmin) header.boundsYmin = v.pos[Y];
			if (v.pos[Z] < header.boundsZmin) header.boundsZmin = v.pos[Z];
		}
		header.boundsXmax += 0.01;
		header.boundsYmax += 0.01;
		header.boundsZmax += 0.01;
		header.boundsXmin -= 0.01;
		header.boundsYmin -= 0.01;
		header.boundsZmin -= 0.01;
	}
	
	public ArrayList<Integer> generateASZones() {
		ArrayList<Integer> zones = new ArrayList<>();
		for (int i=0;i<11;i++) {
			zones.add(Hash.findBIN(header.partName.substring(0,header.partName.length()-1) +"T"+i+"_"+lod));
		}
		return zones;
	}
}