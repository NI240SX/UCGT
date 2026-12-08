package fr.ni240sx.ucgt.damageFile;

import java.nio.ByteBuffer;

import fr.ni240sx.ucgt.shared.reflection.PropertyEntryBase.Renderable;
import javafx.scene.DepthTest;
import javafx.scene.Node;
import javafx.scene.paint.Color;
import javafx.scene.paint.PhongMaterial;
import javafx.scene.shape.CullFace;
import javafx.scene.shape.MeshView;
import javafx.scene.shape.TriangleMesh;
import javafx.scene.shape.VertexFormat;

public class AttachCollisionPlane extends RW implements Renderable{
//	float x1,y1,z1, x2,y2,z2, x3,y3,z3, x4,y4,z4, x5,y5,z5;
	Vector3 v1,v2,v3,v4,norm;
	public AttachCollisionPlane(ByteBuffer in) {
		super(in);
		v1 = new Vector3(in);
		v2 = new Vector3(in);
		v3 = new Vector3(in);
		v4 = new Vector3(in);
		norm = new Vector3(in);
	}
	public Vector3 getV1() {
		return v1;
	}
	public void setV1(Vector3 v1) {
		this.v1 = v1;
	}
	public Vector3 getV2() {
		return v2;
	}
	public void setV2(Vector3 v2) {
		this.v2 = v2;
	}
	public Vector3 getV3() {
		return v3;
	}
	public void setV3(Vector3 v3) {
		this.v3 = v3;
	}
	public Vector3 getV4() {
		return v4;
	}
	public void setV4(Vector3 v4) {
		this.v4 = v4;
	}
	public Vector3 getNorm() {
		return norm;
	}
	public void setNorm(Vector3 norm) {
		this.norm = norm;
	}
	
	@Override
	public String toString() {return "Attach Collision Plane";}

	
	private Node renderItem;
	@Override
	public void setRendered(boolean doRender) {
		if (doRender) {
			var p = this;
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
			renderItem = mv;
			DamageEditorGUI.planesGroup.getChildren().add(mv);
		} else {
			DamageEditorGUI.planesGroup.getChildren().remove(renderItem);
			renderItem = null;
		}
	}
	@Override
	public boolean getRendered() {
		return renderItem != null;
	}
}