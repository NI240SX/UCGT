package fr.ni240sx.ucgt.damageFile;

import java.nio.ByteBuffer;
import java.util.HashMap;

import fr.ni240sx.ucgt.shared.Hash;
import fr.ni240sx.ucgt.shared.reflection.PropertyEntryBase.Renderable;
import javafx.scene.DepthTest;
import javafx.scene.Node;
import javafx.scene.control.Tooltip;
import javafx.scene.paint.Color;
import javafx.scene.paint.PhongMaterial;
import javafx.scene.shape.Sphere;
import javafx.scene.transform.Affine;

public class AttachSocket extends RW implements Renderable{
	
	int m_Name, m_ParentName, m_ChildName;

	Matrix4 m_OriginalTransform; //same matrix twice, usually
	Matrix4 m_Transform;
	
	float m_BreakInsteadName, m_BreakAfterName0, m_BreakAfterName1;
	int m_NumBreakAfterSockets;
	float m_BreakAfterTime, m_BreakInsteadChance, m_Radius;
	float[] m_DamageLevels = new float[3];
	float[] m_ReportThreshold = new float[3];
	float m_LinkDamageLevelName, m_DamageMul, m_WindDownForce;
	int[] m_DamageTargetName = new int[3];
	int m_NumDamageTargets;	
	float m_BreakIn, m_DamageAmount;
	byte m_Flags, m_ConstraintLevel;
	int m_HitCollisionIndex;
	
	AttachConstraintData[] m_Constraints = new AttachConstraintData[9];
	AttachChildData m_Child;
	AttachParentData m_Parent;

	public AttachSocket m_BreakInsteadSocket;
	public AttachSocket[] m_DamageTargetSocket;
	public AttachSocket[] m_BreakAfterSocket;
	public AttachSocket m_LinkDamageLevelSocket;
	
	public AttachSocket(ByteBuffer in, HashMap<Integer, Object> pointers) {
		super(in);
		pointers.put(in.position(), this);
		m_Name=in.getInt();//hash
		m_ParentName=in.getInt();//parent part hash (often CAR)
		m_ChildName=in.getInt();//part hash
		in.getInt();//AAAAAAAA

		//goofy ahh matrix, changes a bit
		//-> matrix seems to convert from one axis convention to the other (X Y Z becomes -Y -Z X or smth)
		//last vector non zero -> part origin/pivot ?
		m_OriginalTransform = new Matrix4(in);

		//-> matrix seems to convert from one axis convention to the other (X Y Z becomes -Y -Z X or smth)
		//last vector non zero -> part origin/pivot ?
		m_Transform = new Matrix4(in);
		
		in.position(in.position()+64); //skips m_TransformInv AAAAAAAA padding
		
		for (int i=0; i<9; i++) {
			m_Constraints[i] = new AttachConstraintData(in);
		}	
		m_BreakInsteadName = in.getInt();
		m_BreakAfterName0 = in.getInt();
		m_BreakAfterName1 = in.getInt();
		m_NumBreakAfterSockets = in.getInt();
		
		m_BreakAfterTime = in.getFloat();
		m_BreakInsteadChance = in.getFloat();
		m_Radius = in.getFloat(); //=0.3f
		m_DamageLevels[0] = in.getFloat(); //50f

		m_DamageLevels[1] = in.getFloat(); //90f
		m_DamageLevels[2] = in.getFloat(); //120f
		m_ReportThreshold[0] = in.getFloat(); //0.9f
		m_ReportThreshold[1] = in.getFloat(); //0.9f
		
		m_ReportThreshold[2] = in.getFloat(); //0.9f
		m_LinkDamageLevelName = in.getInt();
		m_DamageMul = in.getFloat(); //0.5f ??
		m_WindDownForce = in.getFloat();

		m_DamageTargetName[0] = in.getInt();
		m_DamageTargetName[1] = in.getInt();
		m_DamageTargetName[2] = in.getInt();
		m_NumDamageTargets = in.getInt(); //1-3
		
		m_Child = new AttachChildData(in);
		m_Parent = new AttachParentData(in);
		in.position(in.position()+8); //pad_3c8
		in.position(in.position()+0x1c); //pointers
		in.getInt(); //0, datamarker _StateStart
		in.position(in.position() + 0xc);
		m_BreakIn = in.getFloat();
		m_DamageAmount = in.getFloat();
		m_Flags = in.get();
		m_ConstraintLevel = in.get();
		in.getShort(); //pad
		m_HitCollisionIndex = in.getInt();
		in.getInt(); //0, datamarker _StateEnd
		in.position(in.position() + 0xc);
		in.position(in.position() + 4); //final padding
	}
	
	
	
	public int getM_Name() {
		return m_Name;
	}
	public void setM_Name(int m_Name) {
		this.m_Name = m_Name;
	}
	public int getM_ParentName() {
		return m_ParentName;
	}
	public void setM_ParentName(int m_ParentName) {
		this.m_ParentName = m_ParentName;
	}
	public int getM_ChildName() {
		return m_ChildName;
	}
	public void setM_ChildName(int m_ChildName) {
		this.m_ChildName = m_ChildName;
	}
	public Matrix4 getM_OriginalTransform() {
		return m_OriginalTransform;
	}
	public void setM_OriginalTransform(Matrix4 m_OriginalTransform) {
		this.m_OriginalTransform = m_OriginalTransform;
	}
	public Matrix4 getM_Transform() {
		return m_Transform;
	}
	public void setM_Transform(Matrix4 m_Transform) {
		this.m_Transform = m_Transform;
	}
	public float getM_BreakInsteadName() {
		return m_BreakInsteadName;
	}
	public void setM_BreakInsteadName(float m_BreakInsteadName) {
		this.m_BreakInsteadName = m_BreakInsteadName;
	}
	public float getM_BreakAfterName0() {
		return m_BreakAfterName0;
	}
	public void setM_BreakAfterName0(float m_BreakAfterName0) {
		this.m_BreakAfterName0 = m_BreakAfterName0;
	}
	public float getM_BreakAfterName1() {
		return m_BreakAfterName1;
	}
	public void setM_BreakAfterName1(float m_BreakAfterName1) {
		this.m_BreakAfterName1 = m_BreakAfterName1;
	}
	public int getM_NumBreakAfterSockets() {
		return m_NumBreakAfterSockets;
	}
	public void setM_NumBreakAfterSockets(int m_NumBreakAfterSockets) {
		this.m_NumBreakAfterSockets = m_NumBreakAfterSockets;
	}
	public float getM_BreakAfterTime() {
		return m_BreakAfterTime;
	}
	public void setM_BreakAfterTime(float m_BreakAfterTime) {
		this.m_BreakAfterTime = m_BreakAfterTime;
	}
	public float getM_BreakInsteadChance() {
		return m_BreakInsteadChance;
	}
	public void setM_BreakInsteadChance(float m_BreakInsteadChance) {
		this.m_BreakInsteadChance = m_BreakInsteadChance;
	}
	public float getM_Radius() {
		return m_Radius;
	}
	public void setM_Radius(float m_Radius) {
		this.m_Radius = m_Radius;
	}
	public float[] getM_DamageLevels() {
		return m_DamageLevels;
	}
	public void setM_DamageLevels(float[] m_DamageLevels) {
		this.m_DamageLevels = m_DamageLevels;
	}
	public float[] getM_ReportThreshold() {
		return m_ReportThreshold;
	}
	public void setM_ReportThreshold(float[] m_ReportThreshold) {
		this.m_ReportThreshold = m_ReportThreshold;
	}
	public float getM_LinkDamageLevelName() {
		return m_LinkDamageLevelName;
	}
	public void setM_LinkDamageLevelName(float m_LinkDamageLevelName) {
		this.m_LinkDamageLevelName = m_LinkDamageLevelName;
	}
	public float getM_DamageMul() {
		return m_DamageMul;
	}
	public void setM_DamageMul(float m_DamageMul) {
		this.m_DamageMul = m_DamageMul;
	}
	public float getM_WindDownForce() {
		return m_WindDownForce;
	}
	public void setM_WindDownForce(float m_WindDownForce) {
		this.m_WindDownForce = m_WindDownForce;
	}
	public int[] getM_DamageTargetName() {
		return m_DamageTargetName;
	}
	public void setM_DamageTargetName(int[] m_DamageTargetName) {
		this.m_DamageTargetName = m_DamageTargetName;
	}
	public int getM_NumDamageTargets() {
		return m_NumDamageTargets;
	}
	public void setM_NumDamageTargets(int m_NumDamageTargets) {
		this.m_NumDamageTargets = m_NumDamageTargets;
	}
	public float getM_BreakIn() {
		return m_BreakIn;
	}
	public void setM_BreakIn(float m_BreakIn) {
		this.m_BreakIn = m_BreakIn;
	}
	public float getM_DamageAmount() {
		return m_DamageAmount;
	}
	public void setM_DamageAmount(float m_DamageAmount) {
		this.m_DamageAmount = m_DamageAmount;
	}
	public byte getM_Flags() {
		return m_Flags;
	}
	public void setM_Flags(byte m_Flags) {
		this.m_Flags = m_Flags;
	}
	public byte getM_ConstraintLevel() {
		return m_ConstraintLevel;
	}
	public void setM_ConstraintLevel(byte m_ConstraintLevel) {
		this.m_ConstraintLevel = m_ConstraintLevel;
	}
	public int getM_HitCollisionIndex() {
		return m_HitCollisionIndex;
	}
	public void setM_HitCollisionIndex(int m_HitCollisionIndex) {
		this.m_HitCollisionIndex = m_HitCollisionIndex;
	}
	public AttachConstraintData[] getM_Constraints() {
		return m_Constraints;
	}
	public void setM_Constraints(AttachConstraintData[] m_Constraints) {
		this.m_Constraints = m_Constraints;
	}
	public AttachChildData getM_Child() {
		return m_Child;
	}
	public void setM_Child(AttachChildData m_Child) {
		this.m_Child = m_Child;
	}
	
	//fucks up SearchableTreeView
	public AttachParentData getM_Parent() {
		return m_Parent;
	}
	public void setM_Parent(AttachParentData m_Parent) {
		this.m_Parent = m_Parent;
	}
	public AttachSocket getM_BreakInsteadSocket() {
		return m_BreakInsteadSocket;
	}
	public void setM_BreakInsteadSocket(AttachSocket m_BreakInsteadSocket) {
		this.m_BreakInsteadSocket = m_BreakInsteadSocket;
	}
	public AttachSocket[] getM_DamageTargetSocket() {
		return m_DamageTargetSocket;
	}
	public void setM_DamageTargetSocket(AttachSocket[] m_DamageTargetSocket) {
		this.m_DamageTargetSocket = m_DamageTargetSocket;
	}
	public AttachSocket[] getM_BreakAfterSocket() {
		return m_BreakAfterSocket;
	}
	public void setM_BreakAfterSocket(AttachSocket[] m_BreakAfterSocket) {
		this.m_BreakAfterSocket = m_BreakAfterSocket;
	}
	public AttachSocket getM_LinkDamageLevelSocket() {
		return m_LinkDamageLevelSocket;
	}
	public void setM_LinkDamageLevelSocket(AttachSocket m_LinkDamageLevelSocket) {
		this.m_LinkDamageLevelSocket = m_LinkDamageLevelSocket;
	}



	@Override
	public String toString() {return "AttachSocket: "+Hash.getVLT(m_Name);}


	public class AttachConstraintData{
		public float m_AMin, m_AMax, m_AStrength, m_BMin, m_BMax, m_BStrength;
		public float[] m_Data = new float[6];
		public AttachConstraintData(ByteBuffer in) {
			m_AMin = in.getFloat();
			m_AMax = in.getFloat();
			m_AStrength = in.getFloat();
			m_BMin = in.getFloat();
			m_BMax = in.getFloat();
			m_BStrength = in.getFloat();
			for (int i=0; i<6; i++) m_Data[i] = in.getFloat();
		}
		public float getM_AMin() {
			return m_AMin;
		}
		public void setM_AMin(float m_AMin) {
			this.m_AMin = m_AMin;
		}
		public float getM_AMax() {
			return m_AMax;
		}
		public void setM_AMax(float m_AMax) {
			this.m_AMax = m_AMax;
		}
		public float getM_AStrength() {
			return m_AStrength;
		}
		public void setM_AStrength(float m_AStrength) {
			this.m_AStrength = m_AStrength;
		}
		public float getM_BMin() {
			return m_BMin;
		}
		public void setM_BMin(float m_BMin) {
			this.m_BMin = m_BMin;
		}
		public float getM_BMax() {
			return m_BMax;
		}
		public void setM_BMax(float m_BMax) {
			this.m_BMax = m_BMax;
		}
		public float getM_BStrength() {
			return m_BStrength;
		}
		public void setM_BStrength(float m_BStrength) {
			this.m_BStrength = m_BStrength;
		}
		public float[] getM_Data() {
			return m_Data;
		}
		public void setM_Data(float[] m_Data) {
			this.m_Data = m_Data;
		}
		@Override
		public String toString() {return "Attach Constraint Data";}
	}
	public class AttachChildData{
//		int hash1, hash2, hash3;
		Vector3 vec0, vec1, vec2;
		byte b0, b1, b2, b3;
		public AttachBody m_Body;
		public AttachChildData(ByteBuffer in) {
			//length 0x60
//			System.out.println("AttachChildData");
//			for (int i=0; i<6; i++) System.out.println("%08X %08X %08X %08X".formatted(in.getInt(), in.getInt(), in.getInt(), in.getInt()));
			in.getInt(); //pointer
//			hash1 = in.getInt();
//			hash2 = in.getInt();
//			hash3 = in.getInt();
			vec0 = new Vector3(in);
			vec1 = new Vector3(in);
			vec2 = new Vector3(in);
			in.position(in.position()+38); //uninitialized data
			b0 = in.get(); //2 0
			b1 = in.get(); //0 1
			in.get();
			b2 = in.get(); //2 2
			b3 = in.get(); //1 2
			in.position(in.position()+13); //uninitialized
		}
		public Vector3 getVec0() {
			return vec0;
		}
		public void setVec0(Vector3 vec0) {
			this.vec0 = vec0;
		}
		public Vector3 getVec1() {
			return vec1;
		}
		public void setVec1(Vector3 vec1) {
			this.vec1 = vec1;
		}
		public Vector3 getVec2() {
			return vec2;
		}
		public void setVec2(Vector3 vec2) {
			this.vec2 = vec2;
		}
		public byte getB0() {
			return b0;
		}
		public void setB0(byte b0) {
			this.b0 = b0;
		}
		public byte getB1() {
			return b1;
		}
		public void setB1(byte b1) {
			this.b1 = b1;
		}
		public byte getB2() {
			return b2;
		}
		public void setB2(byte b2) {
			this.b2 = b2;
		}
		public byte getB3() {
			return b3;
		}
		public void setB3(byte b3) {
			this.b3 = b3;
		}
		@Override
		public String toString() {return "Attach Child Data";}
	}
	public class AttachParentData{
		public Matrix4 m_RelTransform;
		public AttachTParam m_TransParam;
		public AttachBody m_Body;
		public AttachParentData(ByteBuffer in) {
			in.position(in.position()+0x10); //m_pBody and pad
			m_RelTransform = new Matrix4(in);
			m_TransParam = new AttachTParam(in);
		}
		public Matrix4 getM_RelTransform() {
			return m_RelTransform;
		}
		public void setM_RelTransform(Matrix4 m_RelTransform) {
			this.m_RelTransform = m_RelTransform;
		}
		public AttachTParam getM_TransParam() {
			return m_TransParam;
		}
		public void setM_TransParam(AttachTParam m_TransParam) {
			this.m_TransParam = m_TransParam;
		}
//		public AttachBody getM_Body() {
//			return m_Body;
//		}
//		public void setM_Body(AttachBody m_Body) {
//			this.m_Body = m_Body;
//		}
		@Override
		public String toString() {return "Attach Parent Data";}
	}
	
	
	
	
	private Node renderItem;
	@Override
	public void setRendered(boolean doRender) {
		if (doRender && renderItem == null) {
//			System.out.println("Rendering socket %s".formatted(Hash.getVLT(this.m_Name)));
			var mat = new PhongMaterial(Color.hsb(m_Name, 1, 1, 1));

			var s = new Sphere(0.05);
			var m = this.m_Transform.matrix;
			s.getTransforms().add(new Affine(
					m[0][0], m[1][0], m[2][0], m[3][0],
					m[0][1], m[1][1], m[2][1], m[3][1],
					m[0][2], m[1][2], m[2][2], m[3][2]));
			s.setMaterial(mat);
			s.setDepthTest(DepthTest.ENABLE);

			var t = new Tooltip("""
					Attach Socket %s
					""".formatted(Hash.getVLT(this.m_Name)));
			s.setOnMouseEntered(evt -> t.show(s, evt.getScreenX()+10, evt.getScreenY()+10));
			s.setOnMouseExited(evt -> t.hide());

			
			renderItem = s;
			DamageEditorGUI.planesGroup.getChildren().add(renderItem);
		} else {
//			System.out.println("Hiding socket %s".formatted(Hash.getVLT(this.m_Name)));
			DamageEditorGUI.planesGroup.getChildren().remove(renderItem);
			renderItem = null;
		}	}

	@Override
	public boolean getRendered() {
		// TODO Auto-generated method stub
		return false;
	}
}