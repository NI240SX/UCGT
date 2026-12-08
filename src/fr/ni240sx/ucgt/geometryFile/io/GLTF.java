package fr.ni240sx.ucgt.geometryFile.io;

import java.io.BufferedWriter;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import fr.ni240sx.ucgt.geometryFile.Geometry;
import fr.ni240sx.ucgt.geometryFile.Part;
import fr.ni240sx.ucgt.geometryFile.part.MPoint;
import fr.ni240sx.ucgt.geometryFile.part.TextureUsage;
import fr.ni240sx.ucgt.geometryFile.part.mesh.Material;
import fr.ni240sx.ucgt.geometryFile.part.mesh.Triangle;
import fr.ni240sx.ucgt.geometryFile.part.mesh.Vertex;
import fr.ni240sx.ucgt.shared.Hash;
import fr.ni240sx.ucgt.shared.Utils;
import fr.ni240sx.ucgt.shared.Versions;

import static fr.ni240sx.ucgt.geometryFile.part.mesh.Vertex.*;


public class GLTF {

	public final static int glTF_blender = 571017851;
	public final static int glTF_BINARY = 1179937895; //glb, actually
	public final static int JSON = 1313821514;
	public final static int BIN = 5130562;
	public static final String FileExtension_gltf = ".gltf";
	public static final String FileExtension_glb = ".glb";
	
	public static final String LOD_TRIANGLES_SUFFIX = "-ROADLOD";
	
	public static void load(Geometry geom, File f) throws IOException, JSONException {
		/*
		 * TODO
		 * this is still quite barebones
		 * no format verifications
		 * 
		 * IMPORT
		 * X -> -Y
		 * Y -> Z
		 * Z -> -X
		 * 
		 * EXPORT
		 * X -> -Z
		 * Y -> -X
		 * Z -> Y
		 */
		
		System.out.println("Reading glTF header...");
		long time = System.currentTimeMillis();		
		geom.isImported = true;

		FileInputStream fis = new FileInputStream(f);
		int signature = getNextInt(fis);

		String json = "";
		if (signature == glTF_BINARY) {
			getNextInt(fis); //2, probably number of parts in file
			getNextInt(fis); //total file length
			var jsonLength = getNextInt(fis);
			getNextInt(fis); //JSON magic
			
			var jsonBytes = new byte[jsonLength];
			fis.read(jsonBytes);
			
			//keep fis open for byte buffers setup
			json = new String(jsonBytes, StandardCharsets.UTF_8);
			
		} else {
			fis.close();
			fis = new FileInputStream(f);
			var jsonBytes = new byte[(int) f.length()];
			fis.read(jsonBytes);
			fis.close();
			json = new String(jsonBytes, StandardCharsets.UTF_8);
		}
		
	    
		JSONObject glTF = new JSONObject(json);
		json = null;
		

        System.out.println("Header read in "+(System.currentTimeMillis()-time)+" ms.");
		time = System.currentTimeMillis();
		System.out.println("Unpacking data...");

//		System.out.println(glTF.getJSONObject("asset").getString("generator"));
//		System.out.println(glTF.getJSONObject("asset").getString("version"));
		
		/*
		 * USUAL JSON STRUCTURE
		 * 
		 * obj asset
		 * 		str generator	
		 * 		str version		
		 * opt arr str extensionsUsed
		 * opt arr str extensionsRequired
		 * int scene
		 * arr scenes
		 * 		str name
		 * 		arr int nodes
		 * arr obj nodes
		 * 		opt arr int children
		 * 		opt int mesh
		 * 		str name
		 * 		opt arr float[4] rotation (quaternion ?)
		 * 		opt arr float[3] scale
		 * 		opt arr float[3] translation
		 * arr obj materials
		 * 		str alphaMode="DITHER" probably ("BLEND" specified)
		 * 		bool doubleSided=false (?)
		 * 		obj extensions [key from extensionsUsed -> extension-specific settings]
		 * 		str name
		 * 		obj pbrMetallicRoughness
		 * 				arr float[3] baseColorFactor
		 * 				float metallicFactor
		 * 				float roughnessFactor 
		 * arr obj meshes
		 * 		opt obj extras
		 * 				[propname] = [proptype] (custom properties)
		 * 				arr str targetNames (shape keys names)
		 * 		str name
		 * 		arr obj primitives
		 * 				obj attributes 
		 * 					int POSITION, NORMAL, TEXCOORD_i, TANGENT, COLOR_i, etc
		 * 				int indices
		 * 				opt int material
		 * 				opt arr obj targets (shape keys)
		 * 					int POSITION, NORMAL, TEXCOORD_i, TANGENT, COLOR_i, etc
		 * 		arr float weights (shape keys weight)
		 * opt arr obj skins (armatures, maybe useful for nis models ?)
		 * 		int inverseBindMatrices (-> MAT4[] accessor)
		 * 		arr int joints
		 * 		str name (i guess must be same as node ? cant see a direct link)
		 * arr obj accessors
		 * 		int bufferView
		 * 		int componentType (float, short, etc, see enum)
		 * 		int count
		 * 		opt arr float[3] max (position only)
		 * 		opt arr float[3] min (position only)
		 * 		opt bool normalized (seems set to true for color)
		 * 		str type ["VEC3", "VEC2", "SCALAR", "VEC4", "MAT4"]
		 * arr obj bufferViews
		 * 		int buffer
		 * 		int byteLength
		 * 		int byteOffset
		 * 		int target
		 * arr obj buffers
		 * 		int byteLength
		 */
		
		var scene = glTF.getJSONArray("scenes").getJSONObject(glTF.getInt("scene"));

		var nodes = glTF.getJSONArray("nodes");
		var materials = glTF.getJSONArray("materials");
		var meshes = glTF.getJSONArray("meshes");
		var accessors = glTF.getJSONArray("accessors");
		var bufferViews = glTF.getJSONArray("bufferViews");
		var JSONbuffers = glTF.getJSONArray("buffers");
		
		ByteBuffer[] buffers = new ByteBuffer[JSONbuffers.length()];
		for (int i=0; i<JSONbuffers.length(); i++) {
			byte[] bytes;
			
			if (JSONbuffers.getJSONObject(i).has("uri")) {
				var uri = JSONbuffers.getJSONObject(i).getString("uri").replace("%20", " ");
				var fi = new File(f.getParent()+File.separator+uri);
				bytes = new byte[(int) fi.length()];
				var fis2 = new FileInputStream(fi);
				fis2.read(bytes);
				fis2.close();
			} else {
				var binLength = getNextInt(fis);
				if (JSONbuffers.getJSONObject(i).has("byteLength") && binLength != JSONbuffers.getJSONObject(i).getInt("byteLength")) {
					System.err.println("glTF parser: Data length mismatch for integrated data buffer!\nAnnounced in JSON: %d\nRead in binary data: %d".formatted(JSONbuffers.getJSONObject(i).getInt("byteLength"),binLength));
				}
				getNextInt(fis); //BIN  magic
				
				bytes = new byte[binLength];
				fis.read(bytes);
			}
			buffers[i] = ByteBuffer.wrap(bytes);
			buffers[i].order(ByteOrder.LITTLE_ENDIAN);
		}
		fis.close();
		fis = null;
		JSONbuffers = null;
		
		//TODO materials from gltf ?
		//materials[i] -> extras -> "shader", "light_material", "samplers" and key for each sampler ?
		//feels shit to work with, the ucgt config is better imo
		
		for (int i=0; i<scene.getJSONArray("nodes").length(); i++){
			JSONObject node = nodes.getJSONObject(scene.getJSONArray("nodes").getInt(i));
									
			
			var rotation = node.has("rotation") ? new float[]{ //Quaternion XYZW while Blender shows WXYZ
					node.getJSONArray("rotation").getFloat(0),
					node.getJSONArray("rotation").getFloat(1),
					node.getJSONArray("rotation").getFloat(2),
					node.getJSONArray("rotation").getFloat(3)} : null;
			var scale = node.has("scale") ? new float[]{
					node.getJSONArray("scale").getFloat(0),
					node.getJSONArray("scale").getFloat(1),
					node.getJSONArray("scale").getFloat(2)} : null;
			var translation = node.has("translation") ? new float[]{
					node.getJSONArray("translation").getFloat(0),
					node.getJSONArray("translation").getFloat(1),
					node.getJSONArray("translation").getFloat(2)} : null;
			
			
			if (!node.has("name")) {
				System.err.println("\007glTF Import: Missing name on node %d".formatted(i));
				continue;
			}
			
			if (node.has("children")) System.err.println("glTF Import: Node %s has children, this is currently unsupported!".formatted(node.getString("name")));
			
			if (!node.getString("name").startsWith("_") && !node.getString("name").endsWith(LOD_TRIANGLES_SUFFIX)) {
				if (!node.has("mesh")) {
					System.err.println("\007glTF Import: Missing mesh for node %s".formatted(node.getString("name")));
					continue;
				}
				
				var mesh = meshes.getJSONObject(node.getInt("mesh"));
				if (mesh.has("extras")) {
					for (var s : JSONObject.getNames(mesh.getJSONObject("extras"))) {
						if ("ignoretransform".equals(s.toLowerCase(Locale.ROOT)) || "ignoretransforms".equals(s.toLowerCase(Locale.ROOT)) ||
								"ignore_transform".equals(s.toLowerCase(Locale.ROOT)) || "ignore_transforms".equals(s.toLowerCase(Locale.ROOT))) {
							rotation = null; translation = null; scale = null;
						}
						if ("ignorerotation".equals(s.toLowerCase(Locale.ROOT)) || "ignorerotate".equals(s.toLowerCase(Locale.ROOT)) ||
								"ignore_rotation".equals(s.toLowerCase(Locale.ROOT)) || "ignore_rotate".equals(s.toLowerCase(Locale.ROOT)))
							rotation = null;
						if ("ignoreposition".equals(s.toLowerCase(Locale.ROOT)) || "ignoretranslation".equals(s.toLowerCase(Locale.ROOT)) ||
								"ignore_position".equals(s.toLowerCase(Locale.ROOT)) || "ignore_translation".equals(s.toLowerCase(Locale.ROOT)))
							translation = null;
						if ("ignorescale".equals(s.toLowerCase(Locale.ROOT)) || "ignorescaling".equals(s.toLowerCase(Locale.ROOT)) ||
								"ignore_scale".equals(s.toLowerCase(Locale.ROOT)) || "ignore_scaling".equals(s.toLowerCase(Locale.ROOT)))
							scale = null;
					}
				}
				
				Part[] morphTargets = mesh.has("weights") ? new Part[11] : null; //T0, T1-T10, T0 created later
				
				
				Part curPart = new Part(geom, node.getString("name"));
				
				for (var prim : mesh.getJSONArray("primitives")) {
					JSONObject primitive = (JSONObject)prim;
					
					Material curMat = null;
					if (!primitive.has("material")) {
						System.err.println("\007GLTF Import: Missing material for primitive in node %s".formatted(node.getString("name")));
					} else {
						for (var m : geom.materials) if (m.uniqueName.equals(materials.getJSONObject(primitive.getInt("material")).getString("name"))) {
	        				curMat = new Material(m); //copies the material the mesh uses to make it part specific
	        				curMat.createVerticesBlock(geom.platform);
	        				curPart.mesh.materials.materials.add(curMat);
	        			}
						if (curMat == null) // if no material data is found give a warning and create a fallback material
		        			System.out.println("[glTFLoader] Warning : material "+materials.getJSONObject(primitive.getInt("material")).getString("name")+" not found in config !");
					}
					
					if (curMat == null) {
	        			curMat = Material.getFallbackMaterial(geom);
	    				curMat.createVerticesBlock(geom.platform);
	    				curPart.mesh.materials.materials.add(curMat);
					}
					
					accessAttribute(accessors, bufferViews, buffers, primitive, curMat, "POSITION");
					accessAttribute(accessors, bufferViews, buffers, primitive, curMat, "NORMAL");
					accessAttribute(accessors, bufferViews, buffers, primitive, curMat, "TEXCOORD_0");
					accessAttribute(accessors, bufferViews, buffers, primitive, curMat, "TEXCOORD_1");
					accessAttribute(accessors, bufferViews, buffers, primitive, curMat, "TEXCOORD_2");
					accessAttribute(accessors, bufferViews, buffers, primitive, curMat, "TEXCOORD_3");
					if (geom.IMPORT_importVertexColors) accessAttribute(accessors, bufferViews, buffers, primitive, curMat, "COLOR_0");
					applyTransforms(curMat, translation, rotation, scale);
					
					accessData(accessors, bufferViews, buffers, curMat, "indices", primitive.getInt("indices"));
					
					if (primitive.has("targets") && morphTargets == null) {
						morphTargets = new Part[11]; //T0, T1-T10, T0 created later
					}
					if (primitive.has("targets")) for (int i2=0; i2<primitive.getJSONArray("targets").length(); i2++){
						JSONObject target = primitive.getJSONArray("targets").getJSONObject(i2);
						
						int targetidx = i2;
						if (mesh.has("extras") && mesh.getJSONObject("extras").has("targetNames")) {
							var targetName = mesh.getJSONObject("extras").getJSONArray("targetNames").getString(i2);
							for (int l=0; l<targetName.length(); l++) {
								if (Character.isDigit(targetName.charAt(l))) {
									if (l+1 < targetName.length() && Character.isDigit(targetName.charAt(l+1))) {
										//T10
										if (targetName.charAt(l) == '1' && targetName.charAt(l+1) == '0') targetidx = 10;
									} else {
										targetidx = targetName.charAt(l) - '0';
									}
								}
							}
						}
						assert(morphTargets != null);
						if (morphTargets[targetidx] == null) {
							if (curPart.lod == null) morphTargets[targetidx] = new Part(geom, curPart.name + "_T" + targetidx);
							else morphTargets[targetidx] = new Part(geom, curPart.name.replace("_"+curPart.lod, "") + "_T" + targetidx + "_"+curPart.lod);
						}
						var morphMat = new Material(curMat); //copies the material the mesh uses to make it part specific
						morphMat.createVerticesBlock(geom.platform);
						morphTargets[targetidx].mesh.materials.materials.add(morphMat);

						//read standard vertices
						accessAttribute(accessors, bufferViews, buffers, primitive, morphMat, "POSITION");
						accessAttribute(accessors, bufferViews, buffers, primitive, morphMat, "NORMAL");
						accessAttribute(accessors, bufferViews, buffers, primitive, morphMat, "TEXCOORD_0");
						accessAttribute(accessors, bufferViews, buffers, primitive, morphMat, "TEXCOORD_1");
						accessAttribute(accessors, bufferViews, buffers, primitive, morphMat, "TEXCOORD_2");
						accessAttribute(accessors, bufferViews, buffers, primitive, morphMat, "TEXCOORD_3");
						if (geom.IMPORT_importVertexColors) accessAttribute(accessors, bufferViews, buffers, primitive, morphMat, "COLOR_0");

						//read morph target sparse data
						//accessData(JSONArray accessors, JSONArray bufferViews, ByteBuffer[] buffers, Material curMat, String type, int accessorID)
						if (target.has("POSITION")) accessData(accessors, bufferViews, buffers, morphMat, "POSITION", target.getInt("POSITION"));
						if (target.has("NORMAL")) accessData(accessors, bufferViews, buffers, morphMat, "NORMAL", target.getInt("NORMAL"));
						if (target.has("TEXCOORD_0")) accessData(accessors, bufferViews, buffers, morphMat, "TEXCOORD_0", target.getInt("TEXCOORD_0"));
						if (target.has("TEXCOORD_1")) accessData(accessors, bufferViews, buffers, morphMat, "TEXCOORD_1", target.getInt("TEXCOORD_1"));
						if (target.has("TEXCOORD_2")) accessData(accessors, bufferViews, buffers, morphMat, "TEXCOORD_2", target.getInt("TEXCOORD_2"));
						if (target.has("TEXCOORD_3")) accessData(accessors, bufferViews, buffers, morphMat, "TEXCOORD_3", target.getInt("TEXCOORD_3"));
						if (target.has("COLOR_0") && geom.IMPORT_importVertexColors) accessData(accessors, bufferViews, buffers, morphMat, "COLOR_0", target.getInt("COLOR_0"));
						applyTransforms(morphMat, translation, rotation, scale);
						accessData(accessors, bufferViews, buffers, morphMat, "indices", primitive.getInt("indices"));

						
					}
				}
				
				for (int j=0; j<scene.getJSONArray("nodes").length(); j++) {
					var node2 = nodes.getJSONObject(scene.getJSONArray("nodes").getInt(j));

					if (!node2.has("name")) {
						System.err.println("\007GLTF Import: Missing name on node %d".formatted(i));
						continue;
					}
					
					
					if (node2.getString("name").equals(node.getString("name")+LOD_TRIANGLES_SUFFIX)) {
						if (!node2.has("mesh")) {
							System.err.println("\007GLTF Import: Missing mesh for node %s".formatted(node.getString("name")));
							continue;
						}
						System.out.println("Linking low LOD road triangles for part "+node.getString("name"));
						
						for (var prim : meshes.getJSONObject(node2.getInt("mesh")).getJSONArray("primitives")){
							JSONObject primitive = (JSONObject)prim;
							Material curMat = null;
							if (!primitive.has("material")) {
								System.err.println("\007GLTF Import: Missing material for primitive in node %s".formatted(node.getString("name")));
							} else for (var m : curPart.mesh.materials.materials) if (m.uniqueName.equals(materials.getJSONObject(primitive.getInt("material")).getString("name"))) {
								
								System.out.println("Linking material "+m.generateName());
								
		        				curMat = new Material(m); //copies the material the mesh uses to make it part specific
		        				curMat.createVerticesBlock(geom.platform);
		        				
								accessAttribute(accessors, bufferViews, buffers, primitive, curMat, "POSITION");
								accessAttribute(accessors, bufferViews, buffers, primitive, curMat, "NORMAL");
								accessAttribute(accessors, bufferViews, buffers, primitive, curMat, "TEXCOORD_0");
								accessData(accessors, bufferViews, buffers, curMat, "indices", primitive.getInt("indices"));
								applyTransforms(curMat, translation, rotation, scale);

								//loop on triangles and find the correct vertices
								for (var t : curMat.triangles) {
									int i0 = -1, i1 = -1, i2 = -1;
									for (var v : m.verticesBlock.vertices) {
										if (v.positionNormalEquals(curMat.verticesBlock.vertices.get(t.vert0))) {
											i0 = m.verticesBlock.vertices.indexOf(v);
											break;
										}
									}
									for (var v : m.verticesBlock.vertices) {
										if (v.positionNormalEquals(curMat.verticesBlock.vertices.get(t.vert1))) {
											i1 = m.verticesBlock.vertices.indexOf(v);
											break;
										}
									}
									for (var v : m.verticesBlock.vertices) {
										if (v.positionNormalEquals(curMat.verticesBlock.vertices.get(t.vert2))) {
											i2 = m.verticesBlock.vertices.indexOf(v);
											break;
										}
									}
									if (i1 == -1 || i2 == -1 || i0 == -1) System.out.println("problet");
									m.trianglesReduced.add(new Triangle(i0, i1, i2));
								}
		        			}
						}
					}
				}
				
				if (morphTargets != null) {
					if (curPart.lod == null) geom.parts.add(new Part(curPart, geom.carname, curPart.name + "_T0"));
					else geom.parts.add(new Part(curPart, geom.carname, curPart.name.replace("_"+curPart.lod, "") + "_T0_"+curPart.lod));
				}
				
				
			} else if (node.getString("name").startsWith("_")) {
				
				if (!node.has("mesh")) { //marker using position, rotation and scale of an empty node
					if (rotation == null) System.out.println("No rotation for marker "+node.getString("name")+"!");
					if (translation == null) System.out.println("No translation for marker "+node.getString("name")+"!");
					
					MPoint curMarker = null;
	    			for (var mp : geom.mpointsAll) if (mp.uniqueName.equals(node.getString("name"))) {
	    				curMarker = mp;
	        		}
	    			if (curMarker == null) {
	        			System.out.println("[glTFLoader] Marker "+node.getString("name")+" not found in config !");
	        			curMarker = new MPoint();
	    			}
	    			final var marker = curMarker;

	    			if (translation != null) {
		    			marker.positionY = -translation[X];
		    			marker.positionZ = translation[Y];
		    			marker.positionX = -translation[Z];
	    			} else {
		    			marker.positionY = 0;
		    			marker.positionZ = 0;
		    			marker.positionX = 0;	    				
	    			}
	    			if (scale != null) {
		    			marker.scaleY = -scale[X];
		    			marker.scaleZ = scale[Y];
		    			marker.scaleX = -scale[Z];
	    			} else {
		    			marker.scaleY = 1.0f;
		    			marker.scaleZ = 1.0f;
		    			marker.scaleX = 1.0f;	    				
	    			}
	    			if (rotation != null) {
	    				float x = rotation[0], y = rotation[1], z = rotation[2], w = rotation[3];

	    		        float xx = x * x, yy = y * y, zz = z * z;
	    		        float xy = x * y, xz = x * z, yz = y * z;
	    		        float wx = w * x, wy = w * y, wz = w * z;

	    		        //matrix in gltf
	    		        float m00 = 1.0f - 2.0f * (yy + zz);
	    		        float m01 = 2.0f * (xy - wz);
	    		        float m02 = 2.0f * (xz + wy);

	    		        float m10 = 2.0f * (xy + wz);
	    		        float m11 = 1.0f - 2.0f * (xx + zz);
	    		        float m12 = 2.0f * (yz - wx);

	    		        float m20 = 2.0f * (xz - wy);
	    		        float m21 = 2.0f * (yz + wx);
	    		        float m22 = 1.0f - 2.0f * (xx + yy);

	    		        //move to -y, z, -x
	    		        float c00 =  m22, c01 =  m20, c02 = -m21;
	    		        float c10 =  m02, c11 =  m00, c12 = -m01;
	    		        float c20 = -m12, c21 = -m10, c22 =  m11;

	    		        marker.matrix = new float[][] {
	    		                {c00, c10, c20},
	    		                {c01, c11, c21},
	    		                {c02, c12, c22} 
	    		        };
	    		        
	    		        var result = marker.matrix;
	    			    result[0][0] *= marker.scaleX;
	    			    result[0][1] *= marker.scaleX;
	    			    result[0][2] *= marker.scaleX;
	    			    result[1][0] *= marker.scaleY;
	    			    result[1][1] *= marker.scaleY;
	    			    result[1][2] *= marker.scaleY;
	    			    result[2][0] *= marker.scaleZ;
	    			    result[2][1] *= marker.scaleZ;
	    			    result[2][2] *= marker.scaleZ;
	    			} else marker.matrix = new float[][] {
	    				{1f, 0f, 0f},
	    				{0f, 1f, 0f},
	    				{0f, 0f, 1f}
	    			};

	            	marker.initialized = true; //finish early with this method
					
				} else { //classic marker handling, applying all transforms and finding the center of the mesh
					MPoint curMarker = null;
	    			for (var mp : geom.mpointsAll) if (mp.uniqueName.equals(node.getString("name"))) {
	    				curMarker = mp;
	        		}
	    			if (curMarker == null) {
	        			System.out.println("[glTFLoader] Marker "+node.getString("name")+" not found in config !");
	        			curMarker = new MPoint();
	    			}
	    			final var marker = curMarker;

	    			for (var prim : meshes.getJSONObject(node.getInt("mesh")).getJSONArray("primitives")) {
						JSONObject primitive = (JSONObject)prim;
						
						accessorID = primitive.getJSONObject("attributes").getInt("POSITION");
						bufferViewID = accessors.getJSONObject(accessorID).getInt("bufferView");

						var in = buffers[bufferViews.getJSONObject(bufferViewID).getInt("buffer")];
						var offset = bufferViews.getJSONObject(bufferViewID).getInt("byteOffset");
						var length = bufferViews.getJSONObject(bufferViewID).getInt("byteLength");
						
						in.position(offset);
						while (in.position() < offset + length) {
							var y = -in.getFloat();
							var z = in.getFloat();
							var x = -in.getFloat();
							if (scale != null) {
								y *= scale[X];
								z *= scale[Y];
								x *= scale[Z];				
							}
							if (rotation != null) {
								var vals = new float[] {x,y,z};
								applyQuaternion(vals, rotation);
								x = vals[X];
								y = vals[Y];
								z = vals[Z];
							}
							if (translation != null) {
								y -= translation[X];
								z += translation[Y];
								x -= translation[Z];
							}
							
							VertexData3 v = new VertexData3(x, y, z);
//							if (!marker.verts.contains(v)) 
								marker.verts.add(v);
						}
					}
				}
				
				
				
			}

		}
		
        System.out.println("glTF read in "+(System.currentTimeMillis()-time)+" ms.");
		time = System.currentTimeMillis();
        
		geom.rebuild();
        
        System.out.println("Post-treatment done in "+(System.currentTimeMillis()-time)+" ms.");
		time = System.currentTimeMillis();
	}



	private static void applyTransforms(Material curMat, float[] translation, float[] rotation, float[] scale) {
		for (var v : curMat.verticesBlock.vertices) {
			if (scale != null) {
				v.pos[Y] *= scale[X];
				v.pos[Z] *= scale[Y];
				v.pos[X] *= scale[Z];				
			}
			
			if (rotation != null) {
				applyQuaternion(v.pos, rotation);
				applyQuaternion(v.norm, rotation);
			}
			
			if (translation != null) {
				v.pos[Y] -= translation[X];
				v.pos[Z] += translation[Y];
				v.pos[X] -= translation[Z];
			}
		}
	}

	public static void applyQuaternion(float[] out, float[] rotation) {
		float vx = -out[Y], vy = out[Z], vz = -out[X];
		float qx = rotation[X], qy = rotation[Y], qz = rotation[Z], qw = rotation[W];

		float tx = 2.0f * (qy * vz - qz * vy);
		float ty = 2.0f * (qz * vx - qx * vz);
		float tz = 2.0f * (qx * vy - qy * vx);

		out[Y] = -(vx + qw * tx + (qy * tz - qz * ty));
		out[Z] = (vy + qw * ty + (qz * tx - qx * tz));
		out[X] = -(vz + qw * tz + (qx * ty - qy * tx));
	}

	private static int getNextInt(FileInputStream fis) throws IOException {
		return fis.read() | fis.read() << 8 | fis.read() << 16 | fis.read() << 24;
	}

	
	
	@SuppressWarnings("hiding")
	private static void accessAttribute(JSONArray accessors, JSONArray bufferViews, ByteBuffer[] buffers,
			JSONObject primitive, Material curMat, String type) {
		if (primitive.getJSONObject("attributes").has(type)) {
			var accessorID = primitive.getJSONObject("attributes").getInt(type);
			accessData(accessors, bufferViews, buffers, curMat, type, accessorID);
		}
//		try {
//			
//		} catch (@SuppressWarnings("unused") JSONException e) {
//			//expected
//		}
	}



	@SuppressWarnings("hiding")
	private static void accessData(JSONArray accessors, JSONArray bufferViews, ByteBuffer[] buffers, Material curMat,
			String type, int accessorID) {
		int bufferViewID;
		int[] sparseIndices = null;
		if (accessors.getJSONObject(accessorID).has("sparse")) {
			var sparse = accessors.getJSONObject(accessorID).getJSONObject("sparse");
			sparseIndices = new int[sparse.getInt("count")];
			var sparseIdxBuf = sparse.getJSONObject("indices").getInt("bufferView");
			var compTypeInt = sparse.getJSONObject("indices").getInt("componentType");
			var componentType = ComponentType.get(compTypeInt);
			
			var in = buffers[bufferViews.getJSONObject(sparseIdxBuf).getInt("buffer")];
			var offset = bufferViews.getJSONObject(sparseIdxBuf).getInt("byteOffset");
			var length = bufferViews.getJSONObject(sparseIdxBuf).getInt("byteLength");
			in.position(offset);
			int i=0;
			switch(componentType) {
			case UNSIGNED_BYTE:
				while (in.position() < offset + length) {
					sparseIndices[i++] = Byte.toUnsignedInt(in.get());
				}
				break;
			case UNSIGNED_SHORT:
				while (in.position() < offset + length) {
					sparseIndices[i++] = Short.toUnsignedInt(in.getShort());
				}
				break;
			case UNSIGNED_INT:
				while (in.position() < offset + length) {
					sparseIndices[i++] = in.getInt();
				}
				break;
			default:
				System.err.println("glTF Import: Unsupported component type for sparse data in %s: %s/%d".formatted(type, componentType.toString(), compTypeInt));
			}
			
			
			bufferViewID = sparse.getJSONObject("values").getInt("bufferView");
		} else {
			bufferViewID = accessors.getJSONObject(accessorID).getInt("bufferView");
		}
		
		
		/* morph target
			"sparse":{
				"count":12,
				"indices":{
					"bufferView":16,
					"componentType":5121
				},
				"values":{
					"bufferView":17
				}
			},
		 * hmmmm
		 * indices point to the values to replace
		 * rest is copied from default
		 */
		
		
		var compTypeInt = accessors.getJSONObject(accessorID).getInt("componentType");
		var componentType = ComponentType.get(compTypeInt);
		
		var in = buffers[bufferViews.getJSONObject(bufferViewID).getInt("buffer")];
		var offset = bufferViews.getJSONObject(bufferViewID).getInt("byteOffset");
		var length = bufferViews.getJSONObject(bufferViewID).getInt("byteLength");
		
		in.position(offset);
		int vIndex=0;
		int i=0;
		//TODO no auto welding here!
		switch(type) {
		case "POSITION":
			if (componentType == ComponentType.FLOAT) while (in.position() < offset + length) {
				Vertex v;
				if (sparseIndices == null) {
					v = new Vertex();
					curMat.verticesBlock.vertices.add(v);
				} else {
					vIndex = sparseIndices[i++];
					v = curMat.verticesBlock.vertices.get(vIndex);
				}
				v.pos[Y] -= in.getFloat(); //for sparse
				v.pos[Z] += in.getFloat();
				v.pos[X] -= in.getFloat();
			} else System.err.println("glTF Import: Unsupported component type for %s: %s/%d".formatted(type, componentType.toString(), compTypeInt));
			break;
		case "NORMAL":
			if (componentType == ComponentType.FLOAT) while (in.position() < offset + length) {
				if (sparseIndices != null) vIndex = sparseIndices[i++];
				Vertex v = curMat.verticesBlock.vertices.get(vIndex);
				v.norm[Y] -= in.getFloat();
				v.norm[Z] += in.getFloat();
				v.norm[X] -= in.getFloat();
				vIndex++;
			} else System.err.println("glTF Import: Unsupported component type for %s: %s/%d".formatted(type, componentType.toString(), compTypeInt));
			break;
		case "TEXCOORD_0":
			if (componentType == ComponentType.FLOAT) while (in.position() < offset + length) {
				if (sparseIndices != null) vIndex = sparseIndices[i++];
				Vertex v = curMat.verticesBlock.vertices.get(vIndex);
				v.tex[0][U] += in.getFloat();
				v.tex[0][V] += (1-in.getFloat()); //flip V
				vIndex++;
			} else System.err.println("glTF Import: Unsupported component type for %s: %s/%d".formatted(type, componentType.toString(), compTypeInt));
			break;
		case "TEXCOORD_1":
			if (componentType == ComponentType.FLOAT) while (in.position() < offset + length) {
				if (sparseIndices != null) vIndex = sparseIndices[i++];
				Vertex v = curMat.verticesBlock.vertices.get(vIndex);
				v.tex[1][U] += in.getFloat();
				v.tex[1][V] += (1-in.getFloat()); //flip V
				vIndex++;
			} else System.err.println("glTF Import: Unsupported component type for %s: %s/%d".formatted(type, componentType.toString(), compTypeInt));
			break;
		case "TEXCOORD_2":
			if (componentType == ComponentType.FLOAT) while (in.position() < offset + length) {
				if (sparseIndices != null) vIndex = sparseIndices[i++];
				Vertex v = curMat.verticesBlock.vertices.get(vIndex);
				v.tex[2][U] += in.getFloat();
				v.tex[2][V] += (1-in.getFloat()); //flip V
				vIndex++;
			} else System.err.println("glTF Import: Unsupported component type for %s: %s/%d".formatted(type, componentType.toString(), compTypeInt));
			break;
		case "TEXCOORD_3":
			if (componentType == ComponentType.FLOAT) while (in.position() < offset + length) {
				if (sparseIndices != null) vIndex = sparseIndices[i++];
				Vertex v = curMat.verticesBlock.vertices.get(vIndex);
				v.tex[3][U] += in.getFloat();
				v.tex[3][V] += (1-in.getFloat()); //flip V
				vIndex++;
			} else System.err.println("glTF Import: Unsupported component type for %s: %s/%d".formatted(type, componentType.toString(), compTypeInt));
			break;
		case "COLOR_0":
			if (componentType == ComponentType.UNSIGNED_BYTE) {
				while (in.position() < offset + length) {
					if (sparseIndices != null) vIndex = sparseIndices[i++];
					Vertex v = curMat.verticesBlock.vertices.get(vIndex);
					v.color[R] += Byte.toUnsignedInt(in.get())/255.0f;
					v.color[G] += Byte.toUnsignedInt(in.get())/255.0f;
					v.color[B] += Byte.toUnsignedInt(in.get())/255.0f;
					v.color[A] += Byte.toUnsignedInt(in.get())/255.0f;
					vIndex++;
				}				
			} else if (componentType == ComponentType.UNSIGNED_SHORT) {
				while (in.position() < offset + length) {
					if (sparseIndices != null) vIndex = sparseIndices[i++];
					Vertex v = curMat.verticesBlock.vertices.get(vIndex);
					v.color[R] += Short.toUnsignedInt(in.getShort())/65535.0f;
					v.color[G] += Short.toUnsignedInt(in.getShort())/65535.0f;
					v.color[B] += Short.toUnsignedInt(in.getShort())/65535.0f;
					v.color[A] += Short.toUnsignedInt(in.getShort())/65535.0f;
					vIndex++;
				}
			} else if (componentType == ComponentType.FLOAT) {
				while (in.position() < offset + length) {
					if (sparseIndices != null) vIndex = sparseIndices[i++];
					Vertex v = curMat.verticesBlock.vertices.get(vIndex);
					v.color[R] += in.getFloat();
					v.color[G] += in.getFloat();
					v.color[B] += in.getFloat();
					v.color[A] += in.getFloat();
					vIndex++;
				}
			} else System.err.println("glTF Import: Unsupported component type for %s: %s/%d".formatted(type, componentType.toString(), compTypeInt));
			break;
			
		case "indices":
			if (componentType == ComponentType.UNSIGNED_SHORT) while (in.position() < offset + length) {
				curMat.triangles.add(new Triangle(
						Short.toUnsignedInt(in.getShort()),
						Short.toUnsignedInt(in.getShort()),
						Short.toUnsignedInt(in.getShort())
						));
			} else System.err.println("glTF Import: Unsupported component type for %s: %s/%d".formatted(type, componentType.toString(), compTypeInt));

			break;
		}
	}

	static int accessorID;
	static int bufferViewID;

	public static boolean exportAutosculptAsShapeKeys = false; //i give up, doesn't work right for SOME reason... half broken in blender, random melting in ucgt !

	public static void save(Geometry geom, String f, boolean exportGlb) throws IOException {
		
		//TODO glb export broken
		
		var glTF = new JSONObject();
		var asset = new JSONObject();
		asset.put("generator", "Undercover Geometry Tool v"+Versions.geom_version+" - needeka "+Versions.year);
		asset.put("version", "2.0");
		glTF.put("asset", asset);

		glTF.append("extensionsUsed", "KHR_materials_specular");
//		glTF.append("extensionsUsed", "KHR_materials_ior");
		
		glTF.put("scene", 0);
		var scene = new JSONObject();
		scene.put("name", geom.carname);
		scene.append("nodes", null);
		scene.getJSONArray("nodes").clear();
		glTF.append("scenes", scene);

		var tempTexStorage = new ArrayList<Integer>();
		
		for (var m : geom.materials) {
			var material = new JSONObject();
			material.put("name", m.uniqueName);
			material.put("doubleSided", false);
			alphasearch: {
				for (var n : m.shader.possibleNames) if (n.contains("Alpha")) {
					material.put("alphaMode", "BLENDED");
					break alphasearch;
				}
				for (var t : m.textureUsages) if (t == TextureUsage.OPACITY) {
					material.put("alphaMode", "BLENDED");
					break alphasearch;
				}
			}
			var pbr = new JSONObject();
			JSONObject baseColorTexture;
			
			if (m.textureUsages.contains(TextureUsage.DIFFUSE)) {
				baseColorTexture = new JSONObject();
				if (!tempTexStorage.contains(m.TextureHashes.get(m.textureUsages.indexOf(TextureUsage.DIFFUSE))))
					tempTexStorage.add(m.TextureHashes.get(m.textureUsages.indexOf(TextureUsage.DIFFUSE)));
				baseColorTexture.put("index", tempTexStorage.indexOf(m.TextureHashes.get(m.textureUsages.indexOf(TextureUsage.DIFFUSE))));
				pbr.put("baseColorTexture", baseColorTexture);
			}
			
			if (m.textureUsages.contains(TextureUsage.ROADELEMENTS)) {
				baseColorTexture = new JSONObject();
				if (!tempTexStorage.contains(m.TextureHashes.get(m.textureUsages.indexOf(TextureUsage.ROADELEMENTS))))
					tempTexStorage.add(m.TextureHashes.get(m.textureUsages.indexOf(TextureUsage.ROADELEMENTS)));
				baseColorTexture.put("index", tempTexStorage.indexOf(m.TextureHashes.get(m.textureUsages.indexOf(TextureUsage.ROADELEMENTS))));
				pbr.put("baseColorTexture", baseColorTexture);
			}
			
			if (m.textureUsages.contains(TextureUsage.ROADBASE)) {
				baseColorTexture = new JSONObject();
				if (!tempTexStorage.contains(m.TextureHashes.get(m.textureUsages.indexOf(TextureUsage.ROADBASE))))
					tempTexStorage.add(m.TextureHashes.get(m.textureUsages.indexOf(TextureUsage.ROADBASE)));
				baseColorTexture.put("index", tempTexStorage.indexOf(m.TextureHashes.get(m.textureUsages.indexOf(TextureUsage.ROADBASE))));
				baseColorTexture.put("texCoord", 1);
				pbr.put("baseColorTexture", baseColorTexture);
			}
			
			/*
			 * TODO
			 * roadelements uv map 0
			 * roadbase uv map 1
			 * ...
			 */
			
			
			pbr.put("metallicFactor", 0);
			pbr.put("roughnessFactor", 0);
			material.put("pbrMetallicRoughness",pbr);
			
			if (m.textureUsages.contains(TextureUsage.NORMALMAP)) {
				if (!tempTexStorage.contains(m.TextureHashes.get(m.textureUsages.indexOf(TextureUsage.NORMALMAP))))
					tempTexStorage.add(m.TextureHashes.get(m.textureUsages.indexOf(TextureUsage.NORMALMAP)));
				var normalTexture = new JSONObject();
				normalTexture.put("index", tempTexStorage.indexOf(m.TextureHashes.get(m.textureUsages.indexOf(TextureUsage.NORMALMAP))));
				material.put("normalTexture",normalTexture);
			}
			if (m.textureUsages.contains(TextureUsage.NORMAL)) {
				if (!tempTexStorage.contains(m.TextureHashes.get(m.textureUsages.indexOf(TextureUsage.NORMAL))))
					tempTexStorage.add(m.TextureHashes.get(m.textureUsages.indexOf(TextureUsage.NORMAL)));
				var normalTexture = new JSONObject();
				normalTexture.put("index", tempTexStorage.indexOf(m.TextureHashes.get(m.textureUsages.indexOf(TextureUsage.NORMAL))));
				material.put("normalTexture",normalTexture);
			}
			if (m.textureUsages.contains(TextureUsage.ELEMENTSNORMAL)) {
				if (!tempTexStorage.contains(m.TextureHashes.get(m.textureUsages.indexOf(TextureUsage.ELEMENTSNORMAL))))
					tempTexStorage.add(m.TextureHashes.get(m.textureUsages.indexOf(TextureUsage.ELEMENTSNORMAL)));
				var normalTexture = new JSONObject();
				normalTexture.put("index", tempTexStorage.indexOf(m.TextureHashes.get(m.textureUsages.indexOf(TextureUsage.ELEMENTSNORMAL))));
				material.put("normalTexture",normalTexture);
			}
			if (m.textureUsages.contains(TextureUsage.BASENORMAL)) {
				if (!tempTexStorage.contains(m.TextureHashes.get(m.textureUsages.indexOf(TextureUsage.BASENORMAL))))
					tempTexStorage.add(m.TextureHashes.get(m.textureUsages.indexOf(TextureUsage.BASENORMAL)));
				var normalTexture = new JSONObject();
				normalTexture.put("index", tempTexStorage.indexOf(m.TextureHashes.get(m.textureUsages.indexOf(TextureUsage.BASENORMAL))));
				normalTexture.put("texCoord", 1);
				material.put("normalTexture",normalTexture);
			}
			
			if (m.textureUsages.contains(TextureUsage.SELFILLUMINATION)) {
				if (!tempTexStorage.contains(m.TextureHashes.get(m.textureUsages.indexOf(TextureUsage.SELFILLUMINATION))))
					tempTexStorage.add(m.TextureHashes.get(m.textureUsages.indexOf(TextureUsage.SELFILLUMINATION)));
				var emissiveTexture = new JSONObject();
				emissiveTexture.put("index", tempTexStorage.indexOf(m.TextureHashes.get(m.textureUsages.indexOf(TextureUsage.SELFILLUMINATION))));
				material.put("emissiveFactor", new int[]{1,1,1});
				material.put("emissiveTexture",emissiveTexture);
			}
			if (m.textureUsages.contains(TextureUsage.ILLUMINATE)) {
				if (!tempTexStorage.contains(m.TextureHashes.get(m.textureUsages.indexOf(TextureUsage.ILLUMINATE))))
					tempTexStorage.add(m.TextureHashes.get(m.textureUsages.indexOf(TextureUsage.ILLUMINATE)));
				var emissiveTexture = new JSONObject();
				emissiveTexture.put("index", tempTexStorage.indexOf(m.TextureHashes.get(m.textureUsages.indexOf(TextureUsage.ILLUMINATE))));
				material.put("emissiveFactor", new int[]{1,1,1});
				material.put("emissiveTexture",emissiveTexture);
			}


			if (m.textureUsages.contains(TextureUsage.SPECULAR) || m.textureUsages.contains(TextureUsage.BASESPEC) || m.textureUsages.contains(TextureUsage.REFLECTION)) {
				var extensions = new JSONObject();
				var specular = new JSONObject();
				extensions.put("KHR_materials_specular", specular);
				
				if (m.textureUsages.contains(TextureUsage.SPECULAR)) {
					if (!tempTexStorage.contains(m.TextureHashes.get(m.textureUsages.indexOf(TextureUsage.SPECULAR))))
						tempTexStorage.add(m.TextureHashes.get(m.textureUsages.indexOf(TextureUsage.SPECULAR)));
					var specularColorTexture = new JSONObject();
					specularColorTexture.put("index", tempTexStorage.indexOf(m.TextureHashes.get(m.textureUsages.indexOf(TextureUsage.SPECULAR))));
					specular.put("specularColorTexture",specularColorTexture);
				}
				if (m.textureUsages.contains(TextureUsage.BASESPEC)) {
					if (!tempTexStorage.contains(m.TextureHashes.get(m.textureUsages.indexOf(TextureUsage.BASESPEC))))
						tempTexStorage.add(m.TextureHashes.get(m.textureUsages.indexOf(TextureUsage.BASESPEC)));
					var specularColorTexture = new JSONObject();
					specularColorTexture.put("index", tempTexStorage.indexOf(m.TextureHashes.get(m.textureUsages.indexOf(TextureUsage.BASESPEC))));
					specularColorTexture.put("texCoord", 1);
					specular.put("specularColorTexture",specularColorTexture);
				}
				if (m.textureUsages.contains(TextureUsage.REFLECTION)) {
					if (!tempTexStorage.contains(m.TextureHashes.get(m.textureUsages.indexOf(TextureUsage.REFLECTION))))
						tempTexStorage.add(m.TextureHashes.get(m.textureUsages.indexOf(TextureUsage.REFLECTION)));
					var specularColorTexture = new JSONObject();
					specularColorTexture.put("index", tempTexStorage.indexOf(m.TextureHashes.get(m.textureUsages.indexOf(TextureUsage.REFLECTION))));
					specular.put("specularTexture",specularColorTexture);
				}
				material.put("extensions",extensions);
			}

			
			
			glTF.append("materials", material);
		}
		
		for (int i=0; i<tempTexStorage.size(); i++) {
			var texture = new JSONObject();
//			texture.put("sampler",0); //TODO sampler necessary ?
			texture.put("source",i);
			glTF.append("textures", texture);
			
			texture = new JSONObject();
			texture.put("uri", Hash.getBIN(tempTexStorage.get(i)).replace(geom.carname, "%")+".dds");
			glTF.append("images", texture);
			
		}
		
		accessorID = -1;
		bufferViewID = -1;
		
		var bos = new ByteArrayOutputStream();
		
		
		var partsWithExtraTriangles = new ArrayList<Part>();
		
		int numParts = 0;
		for (var p : geom.parts) {
			if (GLTF.exportAutosculptAsShapeKeys && 
					((p.part.charAt(p.part.length()-3) == '_' && p.part.charAt(p.part.length()-2) == 'T') ||
							p.part.endsWith("_T10"))) continue;
			scene.append("nodes", scene.getJSONArray("nodes").length());
			
			var node = new JSONObject();
			node.put("mesh", numParts);
			node.put("name", p.name);
			glTF.append("nodes", node);
			
			if (p.mesh == null) continue;
			var mesh = new JSONObject();
			mesh.put("name", p.name);
			
			for	(var m : p.mesh.materials.materials) if (m.verticesBlock != null) {
				if (m.trianglesReduced.size() != 0 && !partsWithExtraTriangles.contains(p)) partsWithExtraTriangles.add(p);
				var primitive = new JSONObject();
				var attributes = new JSONObject();
				
				exportPosition(glTF, bos, m, attributes);
				if (m.shader.vertexFormat(geom).hasNormals()) exportNormals(glTF, bos, m, attributes);
				for (int i=0; i<m.shader.vertexFormat(geom).getNumTexChannels(); i++) exportTexcoords(glTF, bos, m, attributes, i);				
				if (m.shader.vertexFormat(geom).hasColor()) exportColors(glTF, bos, m, attributes);
				primitive.put("attributes", attributes);
				
				exportTriangles(glTF, bos, m.triangles, primitive);

				primitive.put("material", geom.materials.indexOf(m));
				mesh.append("primitives", primitive);
			}
			
			if (GLTF.exportAutosculptAsShapeKeys && p.asZones != null) {
				if (!mesh.has("extras")) mesh.put("extras", new JSONObject());
				for (var as : geom.parts) if (p.asZones.zones.contains(as.header.binKey) && !as.part.endsWith("_T0") && as.mesh != null) {
					mesh.append("weights", 0.0f); //default as -> reduced
					mesh.getJSONObject("extras").append("targetNames", as.name);
					
					for (int j=0; j<p.mesh.materials.materials.size(); j++) {
						var m = p.mesh.materials.materials.get(j); 
						var m_sk = as.mesh.materials.materials.get(j); 
						if (m.verticesBlock != null 
						&& m_sk.verticesBlock != null){
							var target = new JSONObject();

//							System.out.println("export shape key for "+m.uniqueName+"/"+m_sk.uniqueName);
							exportPositionShapeKey(glTF, bos, m, m_sk, target);
							if (m.shader.vertexFormat(geom).hasNormals()) exportNormalsShapeKey(glTF, bos, m, m_sk, target);
							for (int i=0; i<m.shader.vertexFormat(geom).getNumTexChannels(); i++) exportTexcoordsShapeKey(glTF, bos, m, m_sk, target, i);
							if (m.shader.vertexFormat(geom).hasColor()) exportColorsShapeKey(glTF, bos, m, m_sk, target);
							
							mesh.getJSONArray("primitives").getJSONObject(j).append("targets", target);
							j++;
						}
					}
//					int j=0;
//					for (var m : as.mesh.materials.materials) if (m.verticesBlock != null) {
//						var target = new JSONObject();
//						exportPosition(glTF, bos, m, target);
//						if (m.shader.vertexFormat(geom).hasNormals()) exportNormals(glTF, bos, m, target);
//						for (int i=0; i<m.shader.vertexFormat(geom).getNumTexChannels(); i++) exportTexcoords(glTF, bos, m, target, i);				
//						if (m.shader.vertexFormat(geom).hasColor()) exportColors(glTF, bos, m, target);						
//						
//						mesh.getJSONArray("primitives").getJSONObject(j).append("targets", target);
//						j++;
//					}
				}				
			}
			
			glTF.append("meshes", mesh);
			numParts++;
		}
		
		
//		int i=0;
		for (var mpc : geom.mpointsPositions) {
			scene.append("nodes", scene.getJSONArray("nodes").length());
        	final float s = 0.05f; //cube half size 
        	
        	var mp = mpc.mpoints.get(0);
        	
			var node = new JSONObject();
//			node.put("mesh", geom.parts.size() + i);
			node.put("mesh", numParts + geom.mpointsPositions.indexOf(mpc));
			node.put("name", mp.uniqueName);
//			i++;
			glTF.append("nodes", node);
			
			var mesh = new JSONObject();
			mesh.put("name", mp.uniqueName);
			
			var primitive = new JSONObject();
			var attributes = new JSONObject();
			
			makeAccessor(glTF, bos.size(), 8*3*4, Target.ARRAY_BUFFER, ComponentType.FLOAT, 8, "VEC3");
			attributes.put("POSITION", accessorID);
			bos.write(makeMPointCubePositions(s, mp));
			primitive.put("attributes", attributes);
			
			makeAccessor(glTF, bos.size(), 12*2*3, Target.ELEMENT_ARRAY_BUFFER, ComponentType.UNSIGNED_SHORT, 12*3, "SCALAR");
			bos.write(makeCubeIndices());

			primitive.put("indices", accessorID);
			mesh.append("primitives", primitive);
			glTF.append("meshes", mesh);
        }

		
		

		for (var p : partsWithExtraTriangles) {
			scene.append("nodes", scene.getJSONArray("nodes").length());
			
			var node = new JSONObject();
			//TODO this will break if there's autosculpt zones, but both shouldn't happen at once (autosculpt buildings ? damn)
			node.put("mesh", geom.parts.size() + geom.mpointsPositions.size() + partsWithExtraTriangles.indexOf(p));
			node.put("name", p.name+LOD_TRIANGLES_SUFFIX);
			glTF.append("nodes", node);

			var mesh = new JSONObject();
			mesh.put("name", p.name+LOD_TRIANGLES_SUFFIX);
			
			for	(var m : p.mesh.materials.materials) if (m.trianglesReduced.size() != 0) {
				var primitive = new JSONObject();
//				var attributes = new JSONObject();
				
//				exportPosition(glTF, bos, m, attributes);
//				if (m.shaderUsage.vertexFormat_PC.hasNormals()) exportNormals(glTF, bos, m, attributes);
//				for (int i=0; i<m.shaderUsage.vertexFormat_PC.getNumTexChannels(); i++) exportTexcoords(glTF, bos, m, attributes, i);				
//				if (m.shaderUsage.vertexFormat_PC.hasColor()) exportColors(glTF, bos, m, attributes);
				
//				attributes.put("POSITION", );
				
//				primitive.put("attributes", attributes);
				primitive.put("attributes", glTF.getJSONArray("meshes").getJSONObject(geom.parts.indexOf(p)).getJSONArray("primitives").getJSONObject(p.mesh.materials.materials.indexOf(m)).getJSONObject("attributes"));
				
				exportTriangles(glTF, bos, m.trianglesReduced, primitive);

				primitive.put("material", geom.materials.indexOf(m));
				mesh.append("primitives", primitive);
			}
			glTF.append("meshes", mesh);
		}
		
		
		
		
		
		
		
		

		var buffer = new JSONObject();
		buffer.put("byteLength", bos.size());
		if (!exportGlb) buffer.put("uri", new File(f).getName().replace("."+ new File(f).getName().split("\\.")[new File(f).getName().split("\\.").length-1], "-data.bin"));
		glTF.append("buffers", buffer);
		
		if (!exportGlb) {
			var bw = new BufferedWriter(new FileWriter(new File(f.replace(".gltf", "").replace(".GLTF", "").replace(".glTF", "")+".gltf")));
			bw.write(glTF.toString());
			bw.close();
			
			var fos = new FileOutputStream(new File(new File(f).getParent() + File.separator + new File(f).getName().replace("."+ new File(f).getName().split("\\.")[new File(f).getName().split("\\.").length-1], "-data.bin")));
			bos.writeTo(fos);
			fos.close();
			
		} else {
			var json = glTF.toString().getBytes(StandardCharsets.UTF_8);
			int suppl = Utils.findAlignment(json.length, 4);
			
			var bb = ByteBuffer.allocate(20);
			bb.order(ByteOrder.LITTLE_ENDIAN);
			bb.putInt(glTF_BINARY);
			bb.putInt(2);
			bb.putInt(20 + json.length + suppl + 8 + bos.size()); //total file length
			bb.putInt(json.length + suppl);
			bb.putInt(JSON);
			
			var fos = new FileOutputStream(new File(f));
			fos.write(bb.array());
			fos.write(json);
			for (int i=0; i<suppl; i++) fos.write(0x20);
			bb = ByteBuffer.allocate(8);
			bb.order(ByteOrder.LITTLE_ENDIAN);
			bb.putInt(BIN);
			bb.putInt(bos.size());
			fos.write(bb.array());
			bos.writeTo(fos);
			fos.close();

			
		}

		
	}



	private static byte[] makeCubeIndices() {
		var bb = ByteBuffer.allocate(12*2*3);
		bb.order(ByteOrder.LITTLE_ENDIAN);

		bb.putShort((short) 0);	bb.putShort((short) 1);	bb.putShort((short) 2);
		bb.putShort((short) 1);	bb.putShort((short) 2);	bb.putShort((short) 3);
		
		bb.putShort((short) 4);	bb.putShort((short) 5);	bb.putShort((short) 6);
		bb.putShort((short) 5);	bb.putShort((short) 6);	bb.putShort((short) 7);

		bb.putShort((short) 0);	bb.putShort((short) 1);	bb.putShort((short) 4);
		bb.putShort((short) 1);	bb.putShort((short) 4);	bb.putShort((short) 5);
		
		bb.putShort((short) 2);	bb.putShort((short) 3);	bb.putShort((short) 6);
		bb.putShort((short) 3);	bb.putShort((short) 6);	bb.putShort((short) 7);

		bb.putShort((short) 0);	bb.putShort((short) 2);	bb.putShort((short) 4);
		bb.putShort((short) 2);	bb.putShort((short) 4);	bb.putShort((short) 6);

		bb.putShort((short) 1);	bb.putShort((short) 3);	bb.putShort((short) 5);
		bb.putShort((short) 3);	bb.putShort((short) 5);	bb.putShort((short) 7);
		return bb.array();
	}



	private static byte[] makeMPointCubePositions(final float s, MPoint mp) {
		var bb = ByteBuffer.allocate(8*3*4);
		bb.order(ByteOrder.LITTLE_ENDIAN);

		bb.putFloat(-mp.positionY-s);	bb.putFloat(mp.positionZ+s);	bb.putFloat(-mp.positionX+s);
		bb.putFloat(-mp.positionY-s);	bb.putFloat(mp.positionZ+s);	bb.putFloat(-mp.positionX-s);
		bb.putFloat(-mp.positionY-s);	bb.putFloat(mp.positionZ-s);	bb.putFloat(-mp.positionX+s);
		bb.putFloat(-mp.positionY-s);	bb.putFloat(mp.positionZ-s);	bb.putFloat(-mp.positionX-s);
		bb.putFloat(-mp.positionY+s);	bb.putFloat(mp.positionZ+s);	bb.putFloat(-mp.positionX+s);
		bb.putFloat(-mp.positionY+s);	bb.putFloat(mp.positionZ+s);	bb.putFloat(-mp.positionX-s);
		bb.putFloat(-mp.positionY+s);	bb.putFloat(mp.positionZ-s);	bb.putFloat(-mp.positionX+s);
		bb.putFloat(-mp.positionY+s);	bb.putFloat(mp.positionZ-s);	bb.putFloat(-mp.positionX-s);
		return bb.array();
	}



	private static void exportTriangles(JSONObject glTF, ByteArrayOutputStream bos, List<Triangle> triangles, JSONObject primitive) throws IOException {
		var bb = ByteBuffer.allocate(triangles.size()*2*3);
		bb.order(ByteOrder.LITTLE_ENDIAN);
		for (var t : triangles) {
			bb.putShort((short) t.vert0);
			bb.putShort((short) t.vert1);
			bb.putShort((short) t.vert2);
		}
		makeAccessor(glTF, bos.size(), triangles.size()*2*3, Target.ELEMENT_ARRAY_BUFFER, ComponentType.UNSIGNED_SHORT, triangles.size()*3, "SCALAR");
		primitive.put("indices", accessorID);
		bos.write(bb.array());
	}



	private static void exportColors(JSONObject glTF, ByteArrayOutputStream bos, Material m, JSONObject attributes)
			throws IOException {
		var bb = ByteBuffer.allocate(m.verticesBlock.vertices.size()*4*4);
		bb.order(ByteOrder.LITTLE_ENDIAN);
		for (var v : m.verticesBlock.vertices) {
			bb.putFloat(v.color[R]);
			bb.putFloat(v.color[G]);
			bb.putFloat(v.color[B]);
			bb.putFloat(v.color[A]);
		}
		makeAccessor(glTF, bos.size(), m.verticesBlock.vertices.size()*4*4, Target.ARRAY_BUFFER, ComponentType.FLOAT, m.verticesBlock.vertices.size(), "VEC4");
		attributes.put("COLOR_0", accessorID);
		bos.write(bb.array());
	}

	private static void exportColorsShapeKey(JSONObject glTF, ByteArrayOutputStream bos, Material m, Material m_sk, JSONObject attributes)
			throws IOException {
		var bb = ByteBuffer.allocate(m.verticesBlock.vertices.size()*4*4);
		bb.order(ByteOrder.LITTLE_ENDIAN);
		for (int i=0; i < m.verticesBlock.vertices.size(); i++) {
			var v = m.verticesBlock.vertices.get(i);
			var v_sk = m_sk.verticesBlock.vertices.get(i);
			bb.putFloat(v_sk.color[R] - v.color[R]);
			bb.putFloat(v_sk.color[G] - v.color[G]);
			bb.putFloat(v_sk.color[B] - v.color[B]);
			bb.putFloat(v_sk.color[A] - v.color[A]);
		}
		makeAccessor(glTF, bos.size(), m.verticesBlock.vertices.size()*4*4, Target.ARRAY_BUFFER, ComponentType.FLOAT, m.verticesBlock.vertices.size(), "VEC4");
		attributes.put("COLOR_0", accessorID);
		bos.write(bb.array());
	}



	private static void exportTexcoords(JSONObject glTF, ByteArrayOutputStream bos, Material m, JSONObject attributes,
			int i) throws IOException {
		var bb = ByteBuffer.allocate(m.verticesBlock.vertices.size()*2*4);
		bb.order(ByteOrder.LITTLE_ENDIAN);
		for (var v : m.verticesBlock.vertices) {
			bb.putFloat(v.tex[i][U]);
			bb.putFloat(1-v.tex[i][V]);
		}
		makeAccessor(glTF, bos.size(), m.verticesBlock.vertices.size()*2*4, Target.ARRAY_BUFFER, ComponentType.FLOAT, m.verticesBlock.vertices.size(), "VEC2");
		attributes.put("TEXCOORD_"+i, accessorID);
		bos.write(bb.array());
	}

	private static void exportTexcoordsShapeKey(JSONObject glTF, ByteArrayOutputStream bos, Material m, Material m_sk, JSONObject attributes,
			int idx) throws IOException {
		var bb = ByteBuffer.allocate(m.verticesBlock.vertices.size()*2*4);
		bb.order(ByteOrder.LITTLE_ENDIAN);
		for (int i=0; i < m.verticesBlock.vertices.size(); i++) {
			var v = m.verticesBlock.vertices.get(i);
			var v_sk = m_sk.verticesBlock.vertices.get(i);
			bb.putFloat(v_sk.tex[idx][U] - v.tex[idx][U]);
			bb.putFloat(1-(v_sk.tex[idx][U] - v.tex[idx][V]));
		}
		makeAccessor(glTF, bos.size(), m.verticesBlock.vertices.size()*2*4, Target.ARRAY_BUFFER, ComponentType.FLOAT, m.verticesBlock.vertices.size(), "VEC2");
		attributes.put("TEXCOORD_"+idx, accessorID);
		bos.write(bb.array());
	}
	
	

	private static void exportNormals(JSONObject glTF, ByteArrayOutputStream bos, Material m, JSONObject attributes)
			throws IOException {
		var bb = ByteBuffer.allocate(m.verticesBlock.vertices.size()*3*4);
		bb.order(ByteOrder.LITTLE_ENDIAN);
		for (var v : m.verticesBlock.vertices) {
			bb.putFloat(-v.norm[Y]);
			bb.putFloat(v.norm[Z]);
			bb.putFloat(-v.norm[X]);
		}
		makeAccessor(glTF, bos.size(), m.verticesBlock.vertices.size()*3*4, Target.ARRAY_BUFFER, ComponentType.FLOAT, m.verticesBlock.vertices.size(), "VEC3");
		attributes.put("NORMAL", accessorID);
		bos.write(bb.array());
	}

	private static void exportNormalsShapeKey(JSONObject glTF, ByteArrayOutputStream bos, Material m, Material m_sk, JSONObject attributes)
			throws IOException {
		var bb = ByteBuffer.allocate(m.verticesBlock.vertices.size()*3*4);
		bb.order(ByteOrder.LITTLE_ENDIAN);
		for (int i=0; i < m.verticesBlock.vertices.size(); i++) {
			var v = m.verticesBlock.vertices.get(i);
			var v_sk = m_sk.verticesBlock.vertices.get(i);
			bb.putFloat(-v_sk.norm[Y]+ v.norm[Y]);
			bb.putFloat(v_sk.norm[Z] - v.norm[Z]);
			bb.putFloat(-v_sk.norm[X]+ v.norm[X]);
		}
		makeAccessor(glTF, bos.size(), m.verticesBlock.vertices.size()*3*4, Target.ARRAY_BUFFER, ComponentType.FLOAT, m.verticesBlock.vertices.size(), "VEC3");
		attributes.put("NORMAL", accessorID);
		bos.write(bb.array());
	}


	private static void exportPosition(JSONObject glTF, ByteArrayOutputStream bos, Material m, JSONObject attributes)
			throws IOException {
		var bb = ByteBuffer.allocate(m.verticesBlock.vertices.size()*3*4);
		bb.order(ByteOrder.LITTLE_ENDIAN);
		for (var v : m.verticesBlock.vertices) {
			bb.putFloat(-v.pos[Y]);
			bb.putFloat(v.pos[Z]);
			bb.putFloat(-v.pos[X]);
		}
		makeAccessor(glTF, bos.size(), m.verticesBlock.vertices.size()*3*4, Target.ARRAY_BUFFER, ComponentType.FLOAT, m.verticesBlock.vertices.size(), "VEC3");
		attributes.put("POSITION", accessorID);
		bos.write(bb.array());
	}

	private static void exportPositionShapeKey(JSONObject glTF, ByteArrayOutputStream bos, Material m, Material m_sk, JSONObject attributes)
			throws IOException {
		var bb = ByteBuffer.allocate(m.verticesBlock.vertices.size()*3*4);
		bb.order(ByteOrder.LITTLE_ENDIAN);
		for (int i=0; i < m.verticesBlock.vertices.size(); i++) {
			var v = m.verticesBlock.vertices.get(i);
			var v_sk = m_sk.verticesBlock.vertices.get(i);
			bb.putFloat(-v_sk.pos[Y]+ v.pos[Y]);
			bb.putFloat(v_sk.pos[Z] - v.pos[Z]);
			bb.putFloat(-v_sk.pos[X]+ v.pos[X]);
		}
		//FIXME partial accessor like blender exported shape keys
		makeAccessor(glTF, bos.size(), m.verticesBlock.vertices.size()*3*4, Target.ARRAY_BUFFER, ComponentType.FLOAT, m.verticesBlock.vertices.size(), "VEC3");
		attributes.put("POSITION", accessorID);
		bos.write(bb.array());
	}



	private static void makeAccessor(JSONObject glTF, int offset, int size, Target target, ComponentType componentType,
			int count, String type) {
		var bufferView = new JSONObject();
		bufferViewID++;
		bufferView.put("buffer", 0);
		bufferView.put("byteLength", size);
		bufferView.put("byteOffset", offset);
		bufferView.put("target", target.value);
		glTF.append("bufferViews", bufferView);
		
		
		var accessor = new JSONObject();
		accessorID++;
		accessor.put("bufferView", bufferViewID);
		accessor.put("componentType", componentType.value);
		accessor.put("count", count);
		accessor.put("type", type);
		glTF.append("accessors", accessor);
	}
}

enum ComponentType{
	BYTE(5120),
	UNSIGNED_BYTE(5121),
	SHORT(5122),
	UNSIGNED_SHORT(5123),
	UNSIGNED_INT(5125),
	FLOAT(5126),
	INVALID(-1);
	
	int value;

	ComponentType(int i) {
		this.value = i;
	}
	
	static ComponentType get(int i) {
		for (var v : values()) if (v.value == i) return v;
		return INVALID;
	}
}

enum Target{
	ARRAY_BUFFER(34962),
	ELEMENT_ARRAY_BUFFER(34963),
	INVALID(-1);
	
	int value;

	Target(int i) {
		this.value = i;
	}
	
	static Target get(int i) {
		for (var v : values()) if (v.value == i) return v;
		return INVALID;
	}
}