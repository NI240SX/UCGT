package fr.ni240sx.ucgt.damageFile;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import fr.ni240sx.ucgt.shared.Hash;
import fr.ni240sx.ucgt.shared.OrbitCameraViewport;
import fr.ni240sx.ucgt.shared.reflection.PropertyEntry;
import fr.ni240sx.ucgt.shared.reflection.PropertyEntryBase;
import fr.ni240sx.ucgt.shared.reflection.ReflectiveTreeItem;
import javafx.application.Application;
import javafx.scene.DepthTest;
import javafx.scene.Group;
import javafx.scene.Scene;
import javafx.scene.control.SplitPane;
import javafx.scene.control.TreeView;
import javafx.scene.paint.Color;
import javafx.scene.paint.PhongMaterial;
import javafx.scene.shape.Box;
import javafx.scene.shape.CullFace;
import javafx.scene.shape.MeshView;
import javafx.scene.shape.Sphere;
import javafx.scene.shape.TriangleMesh;
import javafx.scene.shape.VertexFormat;
import javafx.scene.transform.Transform;
import javafx.stage.Stage;

public 	class DamageDebug3DView extends Application{
	
	Group viewportGroup = new Group();
	
	static String name;
	static Damage damage;	
	
	@Override
	public void start(Stage primaryStage) throws Exception {
		
		
		if (showMorphPlanes) for (var p : damage.m_CollisionMorphPlanes) {
			var mesh = new TriangleMesh();
			mesh.setVertexFormat(VertexFormat.POINT_NORMAL_TEXCOORD);
			mesh.getNormals().addAll(p.norm.x, p.norm.y, p.norm.z);
			mesh.getTexCoords().addAll(0,0);
			mesh.getPoints().addAll(
					p.v1.x, p.v1.y, p.v1.z,
					p.v2.x, p.v2.y, p.v2.z,
					p.v3.x, p.v3.y, p.v3.z,
					p.v4.x, p.v4.y, p.v4.z);
			mesh.getFaces().addAll(
					0,0,0, 1,0,0, 2,0,0,
					1,0,0, 3,0,0, 2,0,0
					);
			var mv = new MeshView(mesh);
			mv.setMaterial(new PhongMaterial(Color.color(Math.random(), Math.random(), Math.random(), 1)));
			mv.setCullFace(CullFace.NONE);
			mv.setDepthTest(DepthTest.ENABLE);
			viewportGroup.getChildren().add(mv);
		}

		if (showCollisionEnv) {
			for (var s : damage.m_CollisionEnv.m_Spheres) {
				var sphere = new Sphere(s.radius);
				sphere.setTranslateX(s.pos.x);
				sphere.setTranslateY(s.pos.y);
				sphere.setTranslateZ(s.pos.z);
				sphere.setMaterial(new PhongMaterial(Color.color(Math.random(), Math.random(), Math.random(), 1)));
				sphere.setDepthTest(DepthTest.ENABLE);
				viewportGroup.getChildren().add(sphere);
			}
			for (var b : damage.m_CollisionEnv.m_Boxes) {
				var box = new Box(b.scale.x, b.scale.y, b.scale.z);			
				var m = b.rot.matrix;
				var transform = Transform.affine(m[0][0], m[0][1], m[0][2], b.pos.x,
						m[1][0], m[1][1], m[1][2], b.pos.y,
						m[2][0], m[2][1], m[2][2], b.pos.z);
				box.getTransforms().add(transform);
				
				box.setMaterial(new PhongMaterial(Color.color(Math.random(), Math.random(), Math.random(), 1)));
				box.setDepthTest(DepthTest.ENABLE);
				viewportGroup.getChildren().add(box);
			}
		}
		
		if (showMeshes) for (var b : damage.m_Bodies) {
			if (b.m_MassSpring == null || b.m_MeshSkin == null) continue;
			
			var mesh = new TriangleMesh();
			mesh.setVertexFormat(VertexFormat.POINT_TEXCOORD);
			mesh.getTexCoords().addAll(0,0);
			
			for (var p : b.m_MassSpring.m_CurrentSys) {
				mesh.getPoints().addAll(p.pos.x, p.pos.y, p.pos.z);
			}
			if (damaged) for (var mt : b.m_MorphTargets) for (int i=0; i<mt.m_MorphDeltas.size(); i++){
				mesh.getPoints().set(i*3, new float[] {
						mesh.getPoints().get(i*3) + mt.m_MorphDeltas.get(i).x,
						mesh.getPoints().get(i*3+1) + mt.m_MorphDeltas.get(i).y,
						mesh.getPoints().get(i*3+2) + mt.m_MorphDeltas.get(i).z
				}, 0, 3);
			}
			for (var f : b.m_MeshSkin.m_Faces) {
				mesh.getFaces().addAll(f.v0, 0, f.v1, 0, f.v2, 0);
			}
			var mv = new MeshView(mesh);
			mv.setMaterial(new PhongMaterial(Color.hsb(b.m_Name, 1, 1, 1)));
			mv.setCullFace(CullFace.NONE);
			mv.setDepthTest(DepthTest.ENABLE);
			viewportGroup.getChildren().add(mv);
		}
		
//		System.out.println("reflection");

        var viewport = new OrbitCameraViewport(viewportGroup, 1024, 600);
        var root = new SplitPane();
        //root.setCenter(viewport);
        
        var tree = new TreeView<PropertyEntryBase>();
//        tree.setRoot(new TreeItem<>(new PropertyEntry(damage, damage.m_CarName)));
        tree.setRoot(new ReflectiveTreeItem(new PropertyEntry(damage, damage.m_CarName)));
        tree.setMinWidth(200);
//        root.setRight(tree);
        
        root.getItems().addAll(viewport, tree);
                
        //TODO build or change tree dynamically only when unfolded
//        buildReflectiveTree(damage, tree.getRoot());
        
        
        
        
        
        Scene scene = new Scene(root, 1024, 600);
        primaryStage.setTitle(name);
        primaryStage.setScene(scene);
        primaryStage.show();
	}

//	private void buildReflectiveTree(Object o, TreeItem<PropertyEntry> itm) {
//		try {
//			if (o == null || o.getClass() == null) return;
//			if (o.getClass() == Boolean.class) {
////				itm.setValue(itm.getValue() + " = " + o.toString());
//				itm.getValue().value.setText(o.toString());
//			} else
//			if (o.getClass() == Integer.class) {
////				itm.setValue(itm.getValue() + " = " + Hash.getVLT((Integer)o, o.toString()));
//				itm.getValue().value.setText(Hash.getVLT((Integer)o, o.toString()));
//			} else
//			if (o.getClass() == Short.class) {
////				itm.setValue(itm.getValue() + " = " + o.toString());
//				itm.getValue().value.setText(o.toString());
//			} else
//			if (o.getClass() == Byte.class) {
////				itm.setValue(itm.getValue() + " = " + o.toString());
//				itm.getValue().value.setText(o.toString());
//			} else
//			if (o.getClass() == Float.class) {
////				itm.setValue(itm.getValue() + " = " + o.toString());
//				itm.getValue().value.setText(o.toString());
//			} else
//			if (o.getClass() == String.class) {
////				itm.setValue(itm.getValue() + " = " + o.toString());
//				itm.getValue().value.setText(o.toString());
//			} else
//			if (Object[].class.isAssignableFrom(o.getClass())) {
//				var l = (Object[])o;
//				for (var c : l) {
//					try {
//					    	var child = new TreeItem<PropertyEntry>(new PropertyEntry(c.toString()));
//					    	buildReflectiveTree(c, child);
//					    	itm.getChildren().add(child);
//						} catch (Exception ex) {
//		//					ex.printStackTrace();
//						}
//				}
//			} else
//			if (List.class.isAssignableFrom(o.getClass())) {
//				var l = (List<?>)o;
//				for (int i=0; i<l.size(); i++) {
//					try {
////					    	var child = new TreeItem<String>(c.toString());
//							var child = new TreeItem<PropertyEntry>(new PropertyEntry("["+i+"]\t"+l.get(i).toString()));
//					    	buildReflectiveTree(l.get(i), child);
//					    	itm.getChildren().add(child);
//						} catch (Exception ex) {
//		//					ex.printStackTrace();
//						}
//				}
//			} else {
//				if (o.getClass() == Matrix4.class) {
////					itm.setValue(itm.getValue() + " =\n" + o.toString());
//					itm.getValue().value.setText(o.toString());
//					itm.getValue().value.setEditable(false);
//				}
//				if (o.getClass() == Vector3.class) {
////					itm.setValue(itm.getValue() + " = " + o.toString());
//					itm.getValue().value.setText(o.toString());
//					itm.getValue().value.setEditable(false);
//				}
//				var beanInfo = Introspector.getBeanInfo(o.getClass());
//				for (PropertyDescriptor pd : beanInfo.getPropertyDescriptors()) 
//					if (
//							!"class".equals(pd.getName()) 
//							&& !"declaringClass".equals(pd.getName())
////							&& !"empty".equals(pd.getName())
////							&& !"blank".equals(pd.getName())
//							) {
//					    try {
//		//					System.out.println(pd.getName() + " = " + pd.getReadMethod().invoke(damage).toString());
////					    	var child = new TreeItem<String>(pd.getName());
//					    	var child = new TreeItem<PropertyEntry>(new PropertyEntry(pd.getName()));
////					    	System.out.println("Trying to access "+pd.getName());
//					    	buildReflectiveTree(pd.getReadMethod().invoke(o), child);
//		//			    	System.out.println(pd.getReadMethod().invoke(o));
//					    	itm.getChildren().add(child);
//						} catch (IllegalArgumentException | IllegalAccessException | InvocationTargetException ex) {
//		//					ex.printStackTrace();
//						}
//			}
//			}
//		} catch (IntrospectionException e) {
////			itm.setValue(itm.getValue() + " = " + o.toString());
////			e.printStackTrace();
//		}
//	}


//	private void buildReflectiveTree2(Object o, TreeItem<String> itm) {
//		try {
//			var beanInfo = Introspector.getBeanInfo(o.getClass());
//			for (PropertyDescriptor pd : beanInfo.getPropertyDescriptors()) {
//			    try {
////					System.out.println(pd.getName() + " = " + pd.getReadMethod().invoke(damage).toString());
//			    	var child = new TreeItem<String>(pd.getName());
////			    	buildReflectiveTree(pd.getReadMethod().invoke(o), child);
//			    	System.out.println("\t"+pd.getReadMethod().invoke(o));
//			    	itm.getChildren().add(child);
//				} catch (IllegalArgumentException | IllegalAccessException | InvocationTargetException ex) {
//					ex.printStackTrace();
//				}
//			}
//		} catch (IntrospectionException e) {
//			itm.setValue(itm.getValue() + " = " + o.toString());
//		}
//	}

	static boolean showMorphPlanes = false;
	static boolean showCollisionEnv = false;
	static boolean showMeshes = true;
	static boolean damaged = false;

	public static void main(String[] args) throws IOException {
		var f = new File("C:\\jeux\\UCE 1.0.1.18\\CARS\\DAMAGE\\MIT_EVO_X_08.damage");
//		var f = new File("C:\\jeux\\UCE 1.0.1.18\\CARS\\DAMAGE\\BMW_M3_E92_08.damage");
//		var f = new File("C:\\jeux\\UCE 1.0.1.18\\CARS\\DAMAGE\\TRF_CAR_SML_03.damage");
//		var f = new File("C:\\jeux\\UCE 1.0.1.18\\CARS\\DAMAGE\\TRF_TRK_DMP_91.damage");
//		var f = new File("C:\\jeux\\UCE 1.0.1.18\\0 VANILLA 1.0.1.18 FILES BACKUP\\\\CARS\\\\DAMAGE\\BUI_GNX_STK_87.damage");
//		var f = new File("C:\\jeux\\UCE 1.0.1.18\\0 VANILLA 1.0.1.18 FILES BACKUP\\CARS\\DAMAGE\\CHR_300_SRT_08.damage");
//		var f = new File("C:\\jeux\\UCE 1.0.1.18\\0 VANILLA 1.0.1.18 FILES BACKUP\\CARS\\DAMAGE\\LAM_GAL_SUP_08.damage");
//		var f = new File("C:\\jeux\\UCE 1.0.1.18\\0 VANILLA 1.0.1.18 FILES BACKUP\\CARS\\DAMAGE\\NIS_350_Z_05.damage");
//		var f = new File("C:\\jeux\\UCE 1.0.1.18\\0 VANILLA 1.0.1.18 FILES BACKUP\\CARS\\DAMAGE\\SUB_WRX_STI_06.damage.old");
		FileInputStream fis = new FileInputStream(f);
		byte [] arr = new byte[(int)f.length()];
		fis.read(arr);
		fis.close();

		Hash.addHashes(new File("data/stuff"));
		Hash.addHashes(new File("data/parts"));
		Hash.addHashes(new File("data/mpoints"));
		Hash.addHashes(new File("data/collisionshashes"));
		
		var in = ByteBuffer.wrap(arr);
		in.getInt();
		damage = new Damage(in);
		name = f.getName();
		launch(args);
	}
}