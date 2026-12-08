package fr.ni240sx.ucgt.damageFile;

import java.nio.ByteBuffer;

import fr.ni240sx.ucgt.shared.reflection.PropertyEntryBase.Renderable;
import javafx.scene.DepthTest;
import javafx.scene.Node;
import javafx.scene.paint.Color;
import javafx.scene.paint.PhongMaterial;
import javafx.scene.shape.Box;
import javafx.scene.shape.Sphere;
import javafx.scene.transform.Transform;

public class CollisionEnvironment extends RW {
	public CGrowableArray<tSphere> m_Spheres;
	public CGrowableArray<tBox> m_Boxes;
	int m_SpheresCnt, m_BoxesCnt;
	public CollisionEnvironment(ByteBuffer in) {
		super(in);
		in.position(in.position() + 0x40*2 + 4); //skip both uninitialized matrices and DeltaTime
		m_Spheres = new CGrowableArray<>(in);
		m_SpheresCnt = in.getInt(); //m_SpheresCnt = 0
		m_Boxes = new CGrowableArray<>(in);
		m_BoxesCnt = in.getInt(); //m_BoxesCnt = 0
		in.getInt(); //padding
	}
	//	@Override
//	public RW load(ByteBuffer in) {return new CollisionEnvironment(in);}
	
	
	public CGrowableArray<tSphere> getM_Spheres() {
		return m_Spheres;
	}
	public void setM_Spheres(CGrowableArray<tSphere> m_Spheres) {
		this.m_Spheres = m_Spheres;
	}
	public CGrowableArray<tBox> getM_Boxes() {
		return m_Boxes;
	}
	public void setM_Boxes(CGrowableArray<tBox> m_Boxes) {
		this.m_Boxes = m_Boxes;
	}
	public int getM_SpheresCnt() {
		return m_SpheresCnt;
	}
	public void setM_SpheresCnt(int m_SpheresCnt) {
		this.m_SpheresCnt = m_SpheresCnt;
	}
	public int getM_BoxesCnt() {
		return m_BoxesCnt;
	}
	public void setM_BoxesCnt(int m_BoxesCnt) {
		this.m_BoxesCnt = m_BoxesCnt;
	}


	@Override
	public String toString() {return "Collision Environment";}

	
	public class tSphere extends RW implements Renderable{
		public Vector3 pos;
		public float radius, mass, vel;
		public tSphere(ByteBuffer in) {
			super(in);
			pos = new Vector3(in);
			radius = in.getFloat();
			mass = in.getFloat();
			vel = in.getFloat();
		}
		public Vector3 getPos() {
			return pos;
		}
		public void setPos(Vector3 pos) {
			this.pos = pos;
		}
		public float getRadius() {
			return radius;
		}
		public void setRadius(float radius) {
			this.radius = radius;
		}
		public float getMass() {
			return mass;
		}
		public void setMass(float mass) {
			this.mass = mass;
		}
		public float getVel() {
			return vel;
		}
		public void setVel(float vel) {
			this.vel = vel;
		}	
		
		@Override
		public String toString() {return "Sphere";}
		
		
		private Node renderItem;
		@Override
		public void setRendered(boolean doRender) {
			if (doRender) {
				var s = this;
				var sphere = new Sphere(s.radius);
				sphere.setTranslateX(s.pos.x);
				sphere.setTranslateY(s.pos.y);
				sphere.setTranslateZ(s.pos.z);
				sphere.setMaterial(new PhongMaterial(Color.color(Math.random(), Math.random(), Math.random(), 1)));
				sphere.setDepthTest(DepthTest.ENABLE);
				renderItem = sphere;
				DamageEditorGUI.collisionEnvGroup.getChildren().add(renderItem);
			} else {
				DamageEditorGUI.collisionEnvGroup.getChildren().remove(renderItem);
				renderItem = null;
			}
		}
		@Override
		public boolean getRendered() {
			return renderItem != null;
		}
	}
	public class tBox extends RW implements Renderable{
		Vector3 pos, scale;
		Matrix4 rot;
		float mass, vel;
		public tBox(ByteBuffer in) {
			super(in);
//			System.out.println("tBox");
//			for (int i=0; i<0xb; i++) System.out.println("%08X %08X %08X %08X".formatted(in.getInt(), in.getInt(), in.getInt(), in.getInt()));
			pos = new Vector3(in);
			in.position(in.position()+4); //AAAAAAAA
			rot = new Matrix4(in);
			in.position(in.position()+0x40); //skip invRot matrix, empty
			scale = new Vector3(in);
			mass = in.getFloat();
			vel = in.getFloat();
			in.position(in.position() + 0xc);

		}
		public Vector3 getPos() {
			return pos;
		}
		public void setPos(Vector3 pos) {
			this.pos = pos;
		}
		public Vector3 getScale() {
			return scale;
		}
		public void setScale(Vector3 scale) {
			this.scale = scale;
		}
		public Matrix4 getRot() {
			return rot;
		}
		public void setRot(Matrix4 rot) {
			this.rot = rot;
		}
		public float getMass() {
			return mass;
		}
		public void setMass(float mass) {
			this.mass = mass;
		}
		public float getVel() {
			return vel;
		}
		public void setVel(float vel) {
			this.vel = vel;
		}
		
		@Override
		public String toString() {return "Box";}


		private Node renderItem;
		@Override
		public void setRendered(boolean doRender) {
			if (doRender) {
				var b = this;
				var box = new Box(b.scale.x, b.scale.y, b.scale.z);			
				var m = b.rot.matrix;
				var transform = Transform.affine(m[0][0], m[0][1], m[0][2], b.pos.x,
						m[1][0], m[1][1], m[1][2], b.pos.y,
						m[2][0], m[2][1], m[2][2], b.pos.z);
				box.getTransforms().add(transform);
				
				box.setMaterial(new PhongMaterial(Color.color(Math.random(), Math.random(), Math.random(), 1)));
				box.setDepthTest(DepthTest.ENABLE);
				renderItem = box;
				DamageEditorGUI.collisionEnvGroup.getChildren().add(renderItem);
			} else {
				DamageEditorGUI.collisionEnvGroup.getChildren().remove(renderItem);
				renderItem = null;
			}
		}
		@Override
		public boolean getRendered() {
			return renderItem != null;
		}
	}
	
	
}