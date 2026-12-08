package fr.ni240sx.ucgt.damageFile;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

import fr.ni240sx.ucgt.shared.Hash;
import fr.ni240sx.ucgt.shared.reflection.PropertyEntryBase.Renderable;
import fr.ni240sx.ucgt.shared.reflection.ReflectiveArrayList;
import javafx.scene.DepthTest;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Tooltip;
import javafx.scene.paint.Color;
import javafx.scene.paint.PhongMaterial;
import javafx.scene.shape.CullFace;
import javafx.scene.shape.DrawMode;
import javafx.scene.shape.MeshView;
import javafx.scene.shape.Sphere;
import javafx.scene.shape.TriangleMesh;
import javafx.scene.shape.VertexFormat;

public class AttachBody extends RW implements Renderable{
	
	int m_Flags, m_Name;
	byte m_ChildrenNum, m_ParentSocketsNum, m_SocketsNum, m_Index;
	int m_MassSpring_ptr; CMassSpring m_MassSpring;
	int m_MeshSkin_ptr; eMeshSkin m_MeshSkin;
	
	Matrix4 m_Transform, m_TransformPrev, m_OriginalTransform, m_ParentRelTransform; //matrix 0, 1, 3 and 4 often the same or almost
	CGrowableArray<Vector3> m_MorphParticleBBMin;
	CGrowableArray<Vector3> m_MorphParticleBBMax;
	CGrowableArray<AttachMorphTarget> m_MorphTargets;
	AttachDamageInfo m_DamageInfo;
	AttachTParam m_TransParam;
	
	List<AttachSocket> m_ParentSockets, m_Sockets;
	List<AttachBody> m_Children;
	AttachBody m_Parent, m_OtherBody, m_MarkerBody;
	Vector3 m_SmackablePivot;
	
	public AttachBody(ByteBuffer in, HashMap<Integer, Object> pointers) {
		super(in);
		pointers.put(in.position(), this);
		//DataMarker _StateStart
		in.getInt(); //0
		in.getInt(); //AAAAAAAA
		in.getInt(); //AAAAAAAA
		in.getInt(); //AAAAAAAA
		
		m_Flags=in.getInt(); //flags ? 10130000 mostly / 10130800 / 10110800 / 10110100 marker

		m_DamageInfo = new AttachDamageInfo(in);
		
		//DataMarker _StateEnd
		in.getInt(); //0
		in.getInt(); //AAAAAAAA
		in.getInt(); //AAAAAAAA
		in.getInt(); //AAAAAAAA
		
		in.getInt(); //pad AAAAAAAA

		//matrix0 (often same, sometimes moved, filled with AAAAAAAA if marker)
		m_Transform = new Matrix4(in);

		//matrix1 (often same, sometimes moved)
		m_TransformPrev = new Matrix4(in);


		m_MorphParticleBBMin = new CGrowableArray<>(in);
		m_MorphParticleBBMax = new CGrowableArray<>(in);

		m_MassSpring_ptr = in.getInt(); //CMassSpring*
		m_Name=in.getInt(); //PART VLT HASH (eg HOOD, MARKER_LICENSE_PLATE_REAR)
		
		m_TransParam = new AttachTParam(in);		

		//matrix3 (often same)
		m_OriginalTransform = new Matrix4(in);

		m_ChildrenNum = in.get();
		m_ParentSocketsNum = in.get();
		m_SocketsNum = in.get();
		m_Index = in.get();
//		intermInt =in.getInt(); //000000FF, not always !
		in.getInt(); //AAAAAAAA
		in.getInt(); //AAAAAAAA
		in.getInt(); //AAAAAAAA
		

		//matrix4 (often same, may have position if marker)
		m_ParentRelTransform = new Matrix4(in);

		//pointers
		in.getInt(); //m_ParentSockets
		in.getInt(); //m_Children
		in.getInt(); //m_Sockets
		in.getInt(); //m_Parent

		m_SmackablePivot = new Vector3(in);
		in.getInt(); //m_OtherBody

		in.getInt(); //m_MarkerBody
		m_MeshSkin_ptr = in.getInt(); //m_MeshSkin
		
//		System.out.println(in.position()); //what the FUCK
		m_MorphTargets = new CGrowableArray<>(in);
//		System.out.println("m_MorphTargets m_nSize=%d, m_nMaxSize=%d, m_ResizeAllowed=%b".formatted(m_MorphTargets.m_nSize, m_MorphTargets.m_nMaxSize, m_MorphTargets.m_ResizeAllowed));
		
		in.getInt(); //0
		in.getInt(); //AAAAAAAA
	}

	@SuppressWarnings("unchecked")
	public void resolvePointers(ByteBuffer in, int m_HeaderSize, HashMap<Integer, Object> pointers, Damage dam) {
		var massSpring = in.getInt(); //m_MassSpring
		//this.m_MassSpring = (CMassSpring) getPointer(massSpring, m_HeaderSize, pointers); //pointers.get(m_HeaderSize+massSpring-1);
		this.m_Parent = (AttachBody) Damage.getPointer(in, m_HeaderSize, pointers);
		this.m_OtherBody = (AttachBody) Damage.getPointer(in, m_HeaderSize, pointers);
		this.m_MarkerBody = (AttachBody) Damage.getPointer(in, m_HeaderSize, pointers);
		var meshSkin = in.getInt(); //m_MeshSkin
//			this.m_MeshSkin = (eMeshSkin) getPointer(massSpring, meshSkin, pointers);
		
		in.position(in.position()+4); //m_ParentSockets array ptr
//			getPointer(in, m_HeaderSize, pointers);
		if (this.m_ParentSocketsNum != 0) {
			this.m_ParentSockets = new ArrayList<>();
			for (int i=0; i<Byte.toUnsignedInt(this.m_ParentSocketsNum); i++)
				this.m_ParentSockets.add((AttachSocket) Damage.getPointer(in, m_HeaderSize, pointers));
		}
		
		in.position(in.position()+4); //m_Children array ptr
//			getPointer(in, m_HeaderSize, pointers);
		if (this.m_ChildrenNum != 0) {
			this.m_Children = new ReflectiveArrayList<>(
					(reg, obj) -> ((ComboBox<AttachBody>)reg).getSelectionModel().select((AttachBody)obj),
					(reg) -> ((ComboBox<AttachBody>)reg).getSelectionModel().getSelectedItem(), 
					() -> new ComboBox<AttachBody>(dam.m_Bodies.asObservableList()), 
					() -> dam.m_Bodies.get(0)
					);
			for (int i=0; i<Byte.toUnsignedInt(this.m_ChildrenNum); i++)
				this.m_Children.add( (AttachBody) Damage.getPointer(in, m_HeaderSize, pointers));
		}

		in.position(in.position()+4); //m_Sockets array ptr
//			getPointer(in, m_HeaderSize, pointers);
		if (this.m_SocketsNum != 0) {
			this.m_Sockets = new ArrayList<>();
			for (int i=0; i<Byte.toUnsignedInt(this.m_SocketsNum); i++)
				this.m_Sockets.add((AttachSocket) Damage.getPointer(in, m_HeaderSize, pointers));
		}
		
		if (massSpring != 0 && m_HeaderSize+massSpring-1 != 0) {
			if (pointers.get(m_HeaderSize+massSpring-1) != this.m_MassSpring) {
				System.err.println("Pointer mismatch for m_MassSpring on "+Hash.getVLT(this.m_Name));
			}
//                (*mem_image_->__vt->ProcessMem)(mem_image_,&pCVar5->m_CurrentSys,4);
//                (*mem_image_->__vt->ProcessMem)(mem_image_,&pCVar5->m_ParticleSysReset,4);
//                (*mem_image_->__vt->ProcessMem)(mem_image_,&pCVar5->m_Spring,4);
//                (*mem_image_->__vt->ProcessMem)(mem_image_,&pCVar5->m_SpringReset,4);
//                (*mem_image_->__vt->ProcessMem)(mem_image_,&pCVar5->m_AngleSpring,4);
//                (*mem_image_->__vt->ProcessMem)(mem_image_,&pCVar5->m_AngleSpringReset,4);
			in.position(in.position()+4*6); 
		}

//			System.out.println("\\/Morph Targets\\/");
		in.position(in.position()+4); //m_MorphTargets array ptr
		
		var morphTargets = in.position();
		in.position(in.position()+4*this.m_MorphTargets.m_nSize); //array data (pointers)
		
		for (int i=0; i<this.m_MorphTargets.m_nSize; i++) { //WHAT THE FUCK
			if (in.getInt(morphTargets + 4*i) != 0)
				in.position(in.position()+4); //m_MorphDeltas array ptr
		}
//			System.out.println("/\\Morph Targets/\\");

		in.position(in.position()+4); //m_MorphParticlesBBMin array ptr
		in.position(in.position()+4); //m_MorphParticlesBBMax array ptr
		
		if (meshSkin != 0 && m_HeaderSize+meshSkin-1 != 0) {
			if (pointers.get(m_HeaderSize+meshSkin-1) != this.m_MeshSkin) {
				System.err.println("Pointer mismatch for MeshSkin on "+Hash.getVLT(this.m_Name));
			}
//                (*mem_image_->__vt->ProcessMem)(mem_image_,&peVar8->m_Faces,4);
//                (*mem_image_->__vt->ProcessMem)(mem_image_,&peVar8->m_SkinInversePoseMatrixPallete,4);
//                (*mem_image_->__vt->ProcessMem)(mem_image_,&peVar8->m_SkinMatrixPallete,4);
//                (*mem_image_->__vt->ProcessMem)(mem_image_,&peVar8->m_DamageAmountsPallete,4);
			in.position(in.position()+4*4);
		}
	}
	
	public int getM_Flags() {
		return m_Flags;
	}
	public void setM_Flags(int m_Flags) {
		this.m_Flags = m_Flags;
	}
	public int getM_Name() {
		return m_Name;
	}
	public void setM_Name(int m_Name) {
		this.m_Name = m_Name;
	}
	public byte getM_ChildrenNum() {
		return m_ChildrenNum;
	}
	public void setM_ChildrenNum(byte m_ChildrenNum) {
		this.m_ChildrenNum = m_ChildrenNum;
	}
	public byte getM_ParentSocketsNum() {
		return m_ParentSocketsNum;
	}
	public void setM_ParentSocketsNum(byte m_ParentSocketsNum) {
		this.m_ParentSocketsNum = m_ParentSocketsNum;
	}
	public byte getM_SocketsNum() {
		return m_SocketsNum;
	}
	public void setM_SocketsNum(byte m_SocketsNum) {
		this.m_SocketsNum = m_SocketsNum;
	}
	public byte getM_Index() {
		return m_Index;
	}
	public void setM_Index(byte m_Index) {
		this.m_Index = m_Index;
	}
	public CMassSpring getM_MassSpring() {
		return m_MassSpring;
	}
	public void setM_MassSpring(CMassSpring m_MassSpring) {
		this.m_MassSpring = m_MassSpring;
	}
	public eMeshSkin getM_MeshSkin() {
		return m_MeshSkin;
	}
	public void setM_MeshSkin(eMeshSkin m_MeshSkin) {
		this.m_MeshSkin = m_MeshSkin;
	}
	public Matrix4 getM_Transform() {
		return m_Transform;
	}
	public void setM_Transform(Matrix4 m_Transform) {
		this.m_Transform = m_Transform;
	}
	public Matrix4 getM_TransformPrev() {
		return m_TransformPrev;
	}
	public void setM_TransformPrev(Matrix4 m_TransformPrev) {
		this.m_TransformPrev = m_TransformPrev;
	}
	public Matrix4 getM_OriginalTransform() {
		return m_OriginalTransform;
	}
	public void setM_OriginalTransform(Matrix4 m_OriginalTransform) {
		this.m_OriginalTransform = m_OriginalTransform;
	}
	public Matrix4 getM_ParentRelTransform() {
		return m_ParentRelTransform;
	}
	public void setM_ParentRelTransform(Matrix4 m_ParentRelTransform) {
		this.m_ParentRelTransform = m_ParentRelTransform;
	}
	public CGrowableArray<Vector3> getM_MorphParticleBBMin() {
		return m_MorphParticleBBMin;
	}
	public void setM_MorphParticleBBMin(CGrowableArray<Vector3> m_MorphParticleBBMin) {
		this.m_MorphParticleBBMin = m_MorphParticleBBMin;
	}
	public CGrowableArray<Vector3> getM_MorphParticleBBMax() {
		return m_MorphParticleBBMax;
	}
	public void setM_MorphParticleBBMax(CGrowableArray<Vector3> m_MorphParticleBBMax) {
		this.m_MorphParticleBBMax = m_MorphParticleBBMax;
	}
	public CGrowableArray<AttachMorphTarget> getM_MorphTargets() {
		return m_MorphTargets;
	}
	public void setM_MorphTargets(CGrowableArray<AttachMorphTarget> m_MorphTargets) {
		this.m_MorphTargets = m_MorphTargets;
	}
	public AttachDamageInfo getM_DamageInfo() {
		return m_DamageInfo;
	}
	public void setM_DamageInfo(AttachDamageInfo m_DamageInfo) {
		this.m_DamageInfo = m_DamageInfo;
	}
	public AttachTParam getM_TransParam() {
		return m_TransParam;
	}
	public void setM_TransParam(AttachTParam m_TransParam) {
		this.m_TransParam = m_TransParam;
	}
	public List<AttachSocket> getM_Sockets() {
		return m_Sockets;
	}
	public void setM_Sockets(List<AttachSocket> m_Sockets) {
		this.m_Sockets = m_Sockets;
	}
	public List<AttachBody> getM_Children() {
		return m_Children;
	}
	public void setM_Children(List<AttachBody> m_Children) {
		this.m_Children = m_Children;
	}
	public Vector3 getM_SmackablePivot() {
		return m_SmackablePivot;
	}
	public void setM_SmackablePivot(Vector3 m_SmackablePivot) {
		this.m_SmackablePivot = m_SmackablePivot;
	}
	public AttachBody getM_MarkerBody() {
		return m_MarkerBody;
	}
	public void setM_MarkerBody(AttachBody m_MarkerBody) {
		this.m_MarkerBody = m_MarkerBody;
	}

	//fucks up with SearchableTreeView
	public List<AttachSocket> getM_ParentSockets() {
		return m_ParentSockets;
	}
	public void setM_ParentSockets(List<AttachSocket> m_ParentSockets) {
		this.m_ParentSockets = m_ParentSockets;
	}
		public AttachBody getM_Parent() {
		return m_Parent;
	}
	public void setM_Parent(AttachBody m_Parent) {
		this.m_Parent = m_Parent;
	}
	public AttachBody getM_OtherBody() {
		return m_OtherBody;
	}
	public void setM_OtherBody(AttachBody m_OtherBody) {
		this.m_OtherBody = m_OtherBody;
	}

	
	@Override
	public String toString() {
		if (this.m_MeshSkin == null) return "AttachBody: "+Hash.getVLT(m_Name);
		return "AttachBody: "+Hash.getVLT(m_Name)+" FFD";
	}


	public static class CMassSpring{
		int m_IntegratorType;
		byte m_Paused;
		byte m_FirstUpdate;
		byte m_InsideIntegration;
		float m_DeltaTime;
		byte m_Debug;
		int m_UpdateFrame;
		CMassSpringParams m_Params;
		int m_ParticleCnt;
		int m_DamagedParticlesNum;
		int m_SpringCnt;
		int m_AngleSpringCnt;
		
		List<tParticle> m_CurrentSys, m_ParticleSysReset;
		List<tSpring> m_Spring, m_SpringReset;
		List<tAngleSpring> m_AngleSpring, m_AngleSpringReset;

		public CMassSpring(ByteBuffer in, HashMap<Integer, Object> pointers) {
			pointers.put(in.position(), this);
			m_IntegratorType = in.getInt();
			m_Paused = in.get();
			m_FirstUpdate = in.get();
			m_InsideIntegration = in.get();
			in.get(); //pad
			m_DeltaTime = in.getFloat();
			m_Debug = in.get();
			in.position(in.position()+3); //pad
			m_UpdateFrame = in.getInt();
			m_Params = new CMassSpringParams(in);
			m_ParticleCnt = in.getInt();
			m_DamagedParticlesNum = in.getInt();
			in.position(in.position()+0x10); //pointers
			//m_CurrentSys
			//m_ParticleSysReset
			//m_Spring
			//m_SpringReset
			m_SpringCnt = in.getInt();
			in.position(in.position()+8); //pointers
			//m_AngleSpring
			//m_AngleSpringReset
			m_AngleSpringCnt = in.getInt();
		}
	
		public static class tParticle{
			Vector3 pos,v;
			float damage;
			byte constrained;
			public tParticle(ByteBuffer in) {
				pos = new Vector3(in);
				v = new Vector3(in);
				damage = in.getFloat();
				constrained = in.get();
				in.position(in.position()+3);
			}
			public Vector3 getPos() {
				return pos;
			}
			public void setPos(Vector3 pos) {
				this.pos = pos;
			}
			public Vector3 getV() {
				return v;
			}
			public void setV(Vector3 v) {
				this.v = v;
			}
			public float getDamage() {
				return damage;
			}
			public void setDamage(float damage) {
				this.damage = damage;
			}
			public byte getConstrained() {
				return constrained;
			}
			public void setConstrained(byte constrained) {
				this.constrained = constrained;
			}

			@Override
			public String toString() {return "tParticle";}

		}
		public static class tSpring{
			float restLen;
			byte p1, p2;
			public tSpring(ByteBuffer in) {
				p1 = in.get();
				p2 = in.get();
				in.position(in.position()+2);
				restLen = in.getFloat();
			}
			public float getRestLen() {
				return restLen;
			}
			public void setRestLen(float restLen) {
				this.restLen = restLen;
			}
			public byte getP1() {
				return p1;
			}
			public void setP1(byte p1) {
				this.p1 = p1;
			}
			public byte getP2() {
				return p2;
			}
			public void setP2(byte p2) {
				this.p2 = p2;
			}
			
			@Override
			public String toString() {return "tSpring";}
	
		}
		public static class tAngleSpring{
			Vector3 color;
			float restAngle, Ks, Kd, Kp;
			byte p1, p2, p3;
			public tAngleSpring(ByteBuffer in) {
				p1 = in.get();
				p2 = in.get();
				in.position(in.position()+1);
				restAngle = in.getFloat();
				Ks = in.getFloat();
				Kd = in.getFloat();
				Kp = in.getFloat();
				color = new Vector3(in);
			}
			public Vector3 getColor() {
				return color;
			}
			public void setColor(Vector3 color) {
				this.color = color;
			}
			public float getRestAngle() {
				return restAngle;
			}
			public void setRestAngle(float restAngle) {
				this.restAngle = restAngle;
			}
			public float getKs() {
				return Ks;
			}
			public void setKs(float ks) {
				Ks = ks;
			}
			public float getKd() {
				return Kd;
			}
			public void setKd(float kd) {
				Kd = kd;
			}
			public float getKp() {
				return Kp;
			}
			public void setKp(float kp) {
				Kp = kp;
			}
			public byte getP1() {
				return p1;
			}
			public void setP1(byte p1) {
				this.p1 = p1;
			}
			public byte getP2() {
				return p2;
			}
			public void setP2(byte p2) {
				this.p2 = p2;
			}
			public byte getP3() {
				return p3;
			}
			public void setP3(byte p3) {
				this.p3 = p3;
			}
			
			@Override
			public String toString() {return "tAngleSpring";}
		}
		
		public int getM_IntegratorType() {
			return m_IntegratorType;
		}
		public void setM_IntegratorType(int m_IntegratorType) {
			this.m_IntegratorType = m_IntegratorType;
		}
		public byte getM_Paused() {
			return m_Paused;
		}
		public void setM_Paused(byte m_Paused) {
			this.m_Paused = m_Paused;
		}
		public byte getM_FirstUpdate() {
			return m_FirstUpdate;
		}
		public void setM_FirstUpdate(byte m_FirstUpdate) {
			this.m_FirstUpdate = m_FirstUpdate;
		}
		public byte getM_InsideIntegration() {
			return m_InsideIntegration;
		}
		public void setM_InsideIntegration(byte m_InsideIntegration) {
			this.m_InsideIntegration = m_InsideIntegration;
		}
		public float getM_DeltaTime() {
			return m_DeltaTime;
		}
		public void setM_DeltaTime(float m_DeltaTime) {
			this.m_DeltaTime = m_DeltaTime;
		}
		public byte getM_Debug() {
			return m_Debug;
		}
		public void setM_Debug(byte m_Debug) {
			this.m_Debug = m_Debug;
		}
		public int getM_UpdateFrame() {
			return m_UpdateFrame;
		}
		public void setM_UpdateFrame(int m_UpdateFrame) {
			this.m_UpdateFrame = m_UpdateFrame;
		}
		public CMassSpringParams getM_Params() {
			return m_Params;
		}
		public void setM_Params(CMassSpringParams m_Params) {
			this.m_Params = m_Params;
		}
		public int getM_ParticleCnt() {
			return m_ParticleCnt;
		}
		public void setM_ParticleCnt(int m_ParticleCnt) {
			this.m_ParticleCnt = m_ParticleCnt;
		}
		public int getM_DamagedParticlesNum() {
			return m_DamagedParticlesNum;
		}
		public void setM_DamagedParticlesNum(int m_DamagedParticlesNum) {
			this.m_DamagedParticlesNum = m_DamagedParticlesNum;
		}
		public int getM_SpringCnt() {
			return m_SpringCnt;
		}
		public void setM_SpringCnt(int m_SpringCnt) {
			this.m_SpringCnt = m_SpringCnt;
		}
		public int getM_AngleSpringCnt() {
			return m_AngleSpringCnt;
		}
		public void setM_AngleSpringCnt(int m_AngleSpringCnt) {
			this.m_AngleSpringCnt = m_AngleSpringCnt;
		}
		public List<tParticle> getM_CurrentSys() {
			return m_CurrentSys;
		}
		public void setM_CurrentSys(List<tParticle> m_CurrentSys) {
			this.m_CurrentSys = m_CurrentSys;
		}
		public List<tParticle> getM_ParticleSysReset() {
			return m_ParticleSysReset;
		}
		public void setM_ParticleSysReset(List<tParticle> m_ParticleSysReset) {
			this.m_ParticleSysReset = m_ParticleSysReset;
		}
		public List<tSpring> getM_Spring() {
			return m_Spring;
		}
		public void setM_Spring(List<tSpring> m_Spring) {
			this.m_Spring = m_Spring;
		}
		public List<tSpring> getM_SpringReset() {
			return m_SpringReset;
		}
		public void setM_SpringReset(List<tSpring> m_SpringReset) {
			this.m_SpringReset = m_SpringReset;
		}
		public List<tAngleSpring> getM_AngleSpring() {
			return m_AngleSpring;
		}
		public void setM_AngleSpring(List<tAngleSpring> m_AngleSpring) {
			this.m_AngleSpring = m_AngleSpring;
		}
		public List<tAngleSpring> getM_AngleSpringReset() {
			return m_AngleSpringReset;
		}
		public void setM_AngleSpringReset(List<tAngleSpring> m_AngleSpringReset) {
			this.m_AngleSpringReset = m_AngleSpringReset;
		}
	
		@Override
		public String toString() {return "C Mass Spring";}
	}
	
	public static class CMassSpringParams{
		boolean mLoaded;
		float m_Kr, m_Kd, m_MaxStretchPercent, m_WallAngle, m_CycleTime, m_Scale, m_RandomizeVertices, 
			m_SphereKd, m_SphereWallKr, m_DrawMaxAngleKs, m_PositionWeldThreshold, m_NormalWeldThreshold, m_UvWeldThreshold,
			m_TimeScale, m_TimeStart, m_RotAngle, m_SkinMinDist, m_SkinMaxDist, m_SkinFalloffBias, m_SkinNormalDistFactor, m_SkinBinormalDistFactor;
		int m_Steps, m_SkipFrames, m_CycleScenarios, m_StartScenario, m_Integrator, m_UseAngleConstraints,
			m_CenterGeometry, m_CollisionPlayback, m_CollisionRecord, m_CreateWalls, m_GeometryTransformRelativeToPivot,
			m_IsDeformable, m_GeometryCreateMesh, m_SkinMaxWeights;
		Vector3 m_Gravity, m_WallAxis, m_CarPosition, m_CarVelocity, m_RotAxis;
		public CMassSpringParams(ByteBuffer in) {
			mLoaded = in.get() != 0; // mLoaded = 00
			in.position(in.position()+3);
			m_Kr = in.getFloat(); //m_Kr = 0.01
			m_Kd = in.getFloat(); //m_Kd = 2.0
			m_Steps = in.getInt(); //m_Steps = 5

			m_Gravity = new Vector3(in);
			m_MaxStretchPercent = in.getFloat(); //m_MaxStretchPercent = 0.01
			
			m_SkipFrames = in.getInt(); //m_SkipFrames = 0
			m_WallAngle = in.getFloat(); //m_WallAngle = 0
			m_WallAxis = new Vector3(in);//0 1 0
			m_CarPosition = new Vector3(in);
			m_CarVelocity = new Vector3(in);
			m_CycleTime = in.getFloat(); //m_CycleTime = 5.0

			m_CycleScenarios = in.getInt(); //m_CycleScenarios = 0
			m_StartScenario = in.getInt(); //m_StartScenario = 1
			m_Scale = in.getFloat(); //m_Scale = 1.0
			m_RandomizeVertices = in.getFloat(); //m_RandomizeVertices = 0

			m_Integrator = in.getInt(); //m_Integrator = 3
			m_SphereKd = in.getFloat(); //m_SphereKd = 0.001
			m_SphereWallKr = in.getFloat(); //m_SphereWallKr = 0.5
			m_UseAngleConstraints = in.getInt(); //m_UseAngleConstraints = 1

			m_DrawMaxAngleKs = in.getFloat(); //m_DrawMaxAngleKs = 50.0
			m_PositionWeldThreshold = in.getFloat(); //m_PositionWeldThreshold = 0.1
			m_NormalWeldThreshold = in.getFloat(); //m_NormalWeldThreshold = 1000.0
			m_UvWeldThreshold = in.getFloat(); //m_UvWeldThreshold = 1000.0
			
			m_CenterGeometry = in.getInt(); //m_CenterGeometry = 1
			m_CollisionPlayback = in.getInt(); //m_CollisionPlayback = 0
			m_CollisionRecord = in.getInt(); //m_CollisionRecord = 0
			m_TimeScale = in.getFloat(); //m_TimeScale = 1.0
			
			m_TimeStart = in.getFloat(); //m_TimeStart = 0
			m_RotAxis = new Vector3(in); //1 0 0
			
			m_RotAngle = in.getFloat(); //m_RotAngle = 0
			m_CreateWalls = in.getInt(); //m_CreateWalls = 0
			m_GeometryTransformRelativeToPivot = in.getInt(); //m_GeometryTransformRelativeToPivot = 0
			m_IsDeformable = in.getInt(); //m_IsDeformable = 0
			
			m_GeometryCreateMesh = in.getInt(); //m_GeometryCreateMesh = 1
			m_SkinMinDist = in.getFloat(); //m_SkinMinDist = 0
			m_SkinMaxDist = in.getFloat(); //m_SkinMaxDist = 0.2
			m_SkinFalloffBias = in.getFloat(); //m_SkinFalloffBias = -1.0
			
			m_SkinNormalDistFactor = in.getFloat(); //m_SkinNormalDistFactor = 1.0
			m_SkinBinormalDistFactor = in.getFloat(); //m_SkinBinormalDistFactor = 1.0
			m_SkinMaxWeights = in.getInt(); //m_SkinMaxWeights = 4
		}
		
		
		public boolean ismLoaded() {
			return mLoaded;
		}
		public void setmLoaded(boolean mLoaded) {
			this.mLoaded = mLoaded;
		}
		public float getM_Kr() {
			return m_Kr;
		}
		public void setM_Kr(float m_Kr) {
			this.m_Kr = m_Kr;
		}
		public float getM_Kd() {
			return m_Kd;
		}
		public void setM_Kd(float m_Kd) {
			this.m_Kd = m_Kd;
		}
		public float getM_MaxStretchPercent() {
			return m_MaxStretchPercent;
		}
		public void setM_MaxStretchPercent(float m_MaxStretchPercent) {
			this.m_MaxStretchPercent = m_MaxStretchPercent;
		}
		public float getM_WallAngle() {
			return m_WallAngle;
		}
		public void setM_WallAngle(float m_WallAngle) {
			this.m_WallAngle = m_WallAngle;
		}
		public float getM_CycleTime() {
			return m_CycleTime;
		}
		public void setM_CycleTime(float m_CycleTime) {
			this.m_CycleTime = m_CycleTime;
		}
		public float getM_Scale() {
			return m_Scale;
		}
		public void setM_Scale(float m_Scale) {
			this.m_Scale = m_Scale;
		}
		public float getM_RandomizeVertices() {
			return m_RandomizeVertices;
		}
		public void setM_RandomizeVertices(float m_RandomizeVertices) {
			this.m_RandomizeVertices = m_RandomizeVertices;
		}
		public float getM_SphereKd() {
			return m_SphereKd;
		}
		public void setM_SphereKd(float m_SphereKd) {
			this.m_SphereKd = m_SphereKd;
		}
		public float getM_SphereWallKr() {
			return m_SphereWallKr;
		}
		public void setM_SphereWallKr(float m_SphereWallKr) {
			this.m_SphereWallKr = m_SphereWallKr;
		}
		public float getM_DrawMaxAngleKs() {
			return m_DrawMaxAngleKs;
		}
		public void setM_DrawMaxAngleKs(float m_DrawMaxAngleKs) {
			this.m_DrawMaxAngleKs = m_DrawMaxAngleKs;
		}
		public float getM_PositionWeldThreshold() {
			return m_PositionWeldThreshold;
		}
		public void setM_PositionWeldThreshold(float m_PositionWeldThreshold) {
			this.m_PositionWeldThreshold = m_PositionWeldThreshold;
		}
		public float getM_NormalWeldThreshold() {
			return m_NormalWeldThreshold;
		}
		public void setM_NormalWeldThreshold(float m_NormalWeldThreshold) {
			this.m_NormalWeldThreshold = m_NormalWeldThreshold;
		}
		public float getM_UvWeldThreshold() {
			return m_UvWeldThreshold;
		}
		public void setM_UvWeldThreshold(float m_UvWeldThreshold) {
			this.m_UvWeldThreshold = m_UvWeldThreshold;
		}
		public float getM_TimeScale() {
			return m_TimeScale;
		}
		public void setM_TimeScale(float m_TimeScale) {
			this.m_TimeScale = m_TimeScale;
		}
		public float getM_TimeStart() {
			return m_TimeStart;
		}
		public void setM_TimeStart(float m_TimeStart) {
			this.m_TimeStart = m_TimeStart;
		}
		public float getM_RotAngle() {
			return m_RotAngle;
		}
		public void setM_RotAngle(float m_RotAngle) {
			this.m_RotAngle = m_RotAngle;
		}
		public float getM_SkinMinDist() {
			return m_SkinMinDist;
		}
		public void setM_SkinMinDist(float m_SkinMinDist) {
			this.m_SkinMinDist = m_SkinMinDist;
		}
		public float getM_SkinMaxDist() {
			return m_SkinMaxDist;
		}
		public void setM_SkinMaxDist(float m_SkinMaxDist) {
			this.m_SkinMaxDist = m_SkinMaxDist;
		}
		public float getM_SkinFalloffBias() {
			return m_SkinFalloffBias;
		}
		public void setM_SkinFalloffBias(float m_SkinFalloffBias) {
			this.m_SkinFalloffBias = m_SkinFalloffBias;
		}
		public float getM_SkinNormalDistFactor() {
			return m_SkinNormalDistFactor;
		}
		public void setM_SkinNormalDistFactor(float m_SkinNormalDistFactor) {
			this.m_SkinNormalDistFactor = m_SkinNormalDistFactor;
		}
		public float getM_SkinBinormalDistFactor() {
			return m_SkinBinormalDistFactor;
		}
		public void setM_SkinBinormalDistFactor(float m_SkinBinormalDistFactor) {
			this.m_SkinBinormalDistFactor = m_SkinBinormalDistFactor;
		}
		public int getM_Steps() {
			return m_Steps;
		}
		public void setM_Steps(int m_Steps) {
			this.m_Steps = m_Steps;
		}
		public int getM_SkipFrames() {
			return m_SkipFrames;
		}
		public void setM_SkipFrames(int m_SkipFrames) {
			this.m_SkipFrames = m_SkipFrames;
		}
		public int getM_CycleScenarios() {
			return m_CycleScenarios;
		}
		public void setM_CycleScenarios(int m_CycleScenarios) {
			this.m_CycleScenarios = m_CycleScenarios;
		}
		public int getM_StartScenario() {
			return m_StartScenario;
		}
		public void setM_StartScenario(int m_StartScenario) {
			this.m_StartScenario = m_StartScenario;
		}
		public int getM_Integrator() {
			return m_Integrator;
		}
		public void setM_Integrator(int m_Integrator) {
			this.m_Integrator = m_Integrator;
		}
		public int getM_UseAngleConstraints() {
			return m_UseAngleConstraints;
		}
		public void setM_UseAngleConstraints(int m_UseAngleConstraints) {
			this.m_UseAngleConstraints = m_UseAngleConstraints;
		}
		public int getM_CenterGeometry() {
			return m_CenterGeometry;
		}
		public void setM_CenterGeometry(int m_CenterGeometry) {
			this.m_CenterGeometry = m_CenterGeometry;
		}
		public int getM_CollisionPlayback() {
			return m_CollisionPlayback;
		}
		public void setM_CollisionPlayback(int m_CollisionPlayback) {
			this.m_CollisionPlayback = m_CollisionPlayback;
		}
		public int getM_CollisionRecord() {
			return m_CollisionRecord;
		}
		public void setM_CollisionRecord(int m_CollisionRecord) {
			this.m_CollisionRecord = m_CollisionRecord;
		}
		public int getM_CreateWalls() {
			return m_CreateWalls;
		}
		public void setM_CreateWalls(int m_CreateWalls) {
			this.m_CreateWalls = m_CreateWalls;
		}
		public int getM_GeometryTransformRelativeToPivot() {
			return m_GeometryTransformRelativeToPivot;
		}
		public void setM_GeometryTransformRelativeToPivot(int m_GeometryTransformRelativeToPivot) {
			this.m_GeometryTransformRelativeToPivot = m_GeometryTransformRelativeToPivot;
		}
		public int getM_IsDeformable() {
			return m_IsDeformable;
		}
		public void setM_IsDeformable(int m_IsDeformable) {
			this.m_IsDeformable = m_IsDeformable;
		}
		public int getM_GeometryCreateMesh() {
			return m_GeometryCreateMesh;
		}
		public void setM_GeometryCreateMesh(int m_GeometryCreateMesh) {
			this.m_GeometryCreateMesh = m_GeometryCreateMesh;
		}
		public int getM_SkinMaxWeights() {
			return m_SkinMaxWeights;
		}
		public void setM_SkinMaxWeights(int m_SkinMaxWeights) {
			this.m_SkinMaxWeights = m_SkinMaxWeights;
		}
		public Vector3 getM_Gravity() {
			return m_Gravity;
		}
		public void setM_Gravity(Vector3 m_Gravity) {
			this.m_Gravity = m_Gravity;
		}
		public Vector3 getM_WallAxis() {
			return m_WallAxis;
		}
		public void setM_WallAxis(Vector3 m_WallAxis) {
			this.m_WallAxis = m_WallAxis;
		}
		public Vector3 getM_CarPosition() {
			return m_CarPosition;
		}
		public void setM_CarPosition(Vector3 m_CarPosition) {
			this.m_CarPosition = m_CarPosition;
		}
		public Vector3 getM_CarVelocity() {
			return m_CarVelocity;
		}
		public void setM_CarVelocity(Vector3 m_CarVelocity) {
			this.m_CarVelocity = m_CarVelocity;
		}
		public Vector3 getM_RotAxis() {
			return m_RotAxis;
		}
		public void setM_RotAxis(Vector3 m_RotAxis) {
			this.m_RotAxis = m_RotAxis;
		}


		@Override
		public String toString() {return "CMassSpringParams";}
	}
	public static class eMeshSkin{
		Vector3 m_Min, m_Max;
		byte m_GridInitialized, m_HelpersInitialized;
		int m_NumHelperMeshEntries, m_NumFaces, m_UpdateFrame, m_SkinMaxWeights;
		
		public List<eMeshSkinControlFace >m_Faces;
		public List<Matrix4> m_SkinInversePoseMatrixPallete;
		
		public eMeshSkin(ByteBuffer in, HashMap<Integer, Object> pointers) {
			pointers.put(in.position(), this);
			m_Min = new Vector3(in);
			in.getFloat();
			m_Max = new Vector3(in);
			in.getFloat();
			in.position(in.position()+8); //pointers
			//m_Grid
			//m_FaceHelper
			m_GridInitialized = in.get();
			m_HelpersInitialized = in.get();
			in.position(in.position()+6); //pad+pointer
			//m_SkinInfoHelperMeshEntries
			m_NumHelperMeshEntries = in.getInt();
			in.position(in.position()+8); //pointers
			//m_CreateSkinJobInputs
			//m_Faces
			m_NumFaces = in.getInt();
			m_UpdateFrame = in.getInt();
			m_SkinMaxWeights = in.getInt();
			in.position(in.position()+0xc+0xc); //pointers+pad
			//m_SkinInversePoseMatrixPallete
			//m_SkinMatrixPallete
			//m_DamageAmountsPallete
		}
		
		
		
		public Vector3 getM_Min() {
			return m_Min;
		}
		public void setM_Min(Vector3 m_Min) {
			this.m_Min = m_Min;
		}
		public Vector3 getM_Max() {
			return m_Max;
		}
		public void setM_Max(Vector3 m_Max) {
			this.m_Max = m_Max;
		}
		public byte getM_GridInitialized() {
			return m_GridInitialized;
		}
		public void setM_GridInitialized(byte m_GridInitialized) {
			this.m_GridInitialized = m_GridInitialized;
		}
		public byte getM_HelpersInitialized() {
			return m_HelpersInitialized;
		}
		public void setM_HelpersInitialized(byte m_HelpersInitialized) {
			this.m_HelpersInitialized = m_HelpersInitialized;
		}
		public int getM_NumHelperMeshEntries() {
			return m_NumHelperMeshEntries;
		}
		public void setM_NumHelperMeshEntries(int m_NumHelperMeshEntries) {
			this.m_NumHelperMeshEntries = m_NumHelperMeshEntries;
		}
		public int getM_NumFaces() {
			return m_NumFaces;
		}
		public void setM_NumFaces(int m_NumFaces) {
			this.m_NumFaces = m_NumFaces;
		}
		public int getM_UpdateFrame() {
			return m_UpdateFrame;
		}
		public void setM_UpdateFrame(int m_UpdateFrame) {
			this.m_UpdateFrame = m_UpdateFrame;
		}
		public int getM_SkinMaxWeights() {
			return m_SkinMaxWeights;
		}
		public void setM_SkinMaxWeights(int m_SkinMaxWeights) {
			this.m_SkinMaxWeights = m_SkinMaxWeights;
		}
		public List<eMeshSkinControlFace> getM_Faces() {
			return m_Faces;
		}
		public void setM_Faces(List<eMeshSkinControlFace> m_Faces) {
			this.m_Faces = m_Faces;
		}
		public List<Matrix4> getM_SkinInversePoseMatrixPallete() {
			return m_SkinInversePoseMatrixPallete;
		}
		public void setM_SkinInversePoseMatrixPallete(List<Matrix4> m_SkinInversePoseMatrixPallete) {
			this.m_SkinInversePoseMatrixPallete = m_SkinInversePoseMatrixPallete;
		}


		public class eMeshSkinControlFace{
			byte v0, v1, v2;
			public eMeshSkinControlFace(ByteBuffer in) {
				v0 = in.get();
				v1 = in.get();
				v2 = in.get();
				in.get();
			}
			
			
			public byte getV0() {
				return v0;
			}


			public void setV0(byte v0) {
				this.v0 = v0;
			}


			public byte getV1() {
				return v1;
			}


			public void setV1(byte v1) {
				this.v1 = v1;
			}


			public byte getV2() {
				return v2;
			}


			public void setV2(byte v2) {
				this.v2 = v2;
			}


			@Override
			public String toString() {return "eMeshSkinControlFace";}
		}

		@Override
		public String toString() {return "eMeshSkin";}

	}

	public static class AttachDamageInfo{
		private byte mPrevFlags, mFlags;
		private short mSlotID;
		private float mPrevAmount, mAmount;
		private Vector3 mPosition;
		public AttachDamageInfo(ByteBuffer in) {
			//AttachDamageInfo
			mPrevFlags = in.get(); //mPrevFlags = 0
			mFlags = in.get(); //mFlags = 0
			mSlotID = in.getShort(); //mSlotID = 0xFFFF
			mPrevAmount = in.getFloat(); //mPrevAmount = 0
			mAmount =in.getFloat(); //mAmount = 0

			mPosition = new Vector3(in);
		}
		
		
		public byte getmPrevFlags() {
			return mPrevFlags;
		}
		public void setmPrevFlags(byte mPrevFlags) {
			this.mPrevFlags = mPrevFlags;
		}
		public byte getmFlags() {
			return mFlags;
		}
		public void setmFlags(byte mFlags) {
			this.mFlags = mFlags;
		}
		public short getmSlotID() {
			return mSlotID;
		}
		public void setmSlotID(short mSlotID) {
			this.mSlotID = mSlotID;
		}
		public float getmPrevAmount() {
			return mPrevAmount;
		}
		public void setmPrevAmount(float mPrevAmount) {
			this.mPrevAmount = mPrevAmount;
		}
		public float getmAmount() {
			return mAmount;
		}
		public void setmAmount(float mAmount) {
			this.mAmount = mAmount;
		}
		public Vector3 getmPosition() {
			return mPosition;
		}
		public void setmPosition(Vector3 mPosition) {
			this.mPosition = mPosition;
		}

		@Override
		public String toString() {
			return "AttachDamageInfo";
		}
	}
	
	public class AttachMorphTarget extends RW{
		@SuppressWarnings("hiding")
		int m_Name;
		@SuppressWarnings("hiding")
		Matrix4 m_OriginalTransform;
		byte m_ParticleNum, m_IsMirroredTarget;
		float m_Weight;
		List<Vector3> m_MorphDeltas;
		public AttachMorphTarget(ByteBuffer in) {
			super(in);
//			System.out.println("AttachMorphTarget");
//			for (int i=0; i<6; i++) System.out.println("%08X %08X %08X %08X".formatted(in.getInt(), in.getInt(), in.getInt(), in.getInt()));
			m_Name = in.getInt();
			in.position(in.position()+0xc); //skip pointer and padding
			//m_MorphDeltas Vector3*
			m_OriginalTransform = new Matrix4(in);
			m_ParticleNum = in.get();
			m_IsMirroredTarget = in.get();
			in.getShort(); //pad
			m_Weight = in.getFloat();
			in.position(in.position()+8);
		}
		public int getM_Name() {
			return m_Name;
		}
		public void setM_Name(int m_Name) {
			this.m_Name = m_Name;
		}
		public Matrix4 getM_OriginalTransform() {
			return m_OriginalTransform;
		}
		public void setM_OriginalTransform(Matrix4 m_OriginalTransform) {
			this.m_OriginalTransform = m_OriginalTransform;
		}
		public byte getM_ParticleNum() {
			return m_ParticleNum;
		}
		public void setM_ParticleNum(byte m_ParticleNum) {
			this.m_ParticleNum = m_ParticleNum;
		}
		public byte getM_IsMirroredTarget() {
			return m_IsMirroredTarget;
		}
		public void setM_IsMirroredTarget(byte m_IsMirroredTarget) {
			this.m_IsMirroredTarget = m_IsMirroredTarget;
		}
		public float getM_Weight() {
			return m_Weight;
		}
		public void setM_Weight(float m_Weight) {
			this.m_Weight = m_Weight;
			updateMorph();
		}
		public List<Vector3> getM_MorphDeltas() {
			return m_MorphDeltas;
		}
		public void setM_MorphDeltas(List<Vector3> m_MorphDeltas) {
			this.m_MorphDeltas = m_MorphDeltas;
		}
		
		@Override
		public String toString() {return "Attach Morph Target: "+Hash.getVLT(m_Name);}
	}
	
	
	private Node renderItem;
	private TriangleMesh renderMesh;
	@Override
	public void setRendered(boolean doRender) {
		if (doRender && renderItem == null) {
//			System.out.println("Rendering body %s".formatted(Hash.getVLT(this.m_Name)));
			var b = this;
			var grp = new Group();
			var mat = new PhongMaterial(Color.hsb(b.m_Name, 1, 1, 1));
			
			if (b.m_MassSpring == null) return;
			
			var mesh = new TriangleMesh();
			mesh.setVertexFormat(VertexFormat.POINT_TEXCOORD);
			mesh.getTexCoords().addAll(0,0);
			
			for (var p : b.m_MassSpring.m_CurrentSys) {
				mesh.getPoints().addAll(p.pos.x, p.pos.y, p.pos.z);
				if (b.m_MeshSkin != null) continue; //uncomment once the indices fuckup is known
				var s = new Sphere(0.05);
				s.setTranslateX(p.pos.x); //TODO apply parent transform!
				s.setTranslateY(p.pos.y);
				s.setTranslateZ(p.pos.z);
				s.setMaterial(mat);
				s.setDepthTest(DepthTest.ENABLE);
				grp.getChildren().add(s);
			}

			renderMesh = mesh;
			updateMorph();
			
			if (b.m_MeshSkin != null) for (var f : b.m_MeshSkin.m_Faces) {
				mesh.getFaces().addAll(Byte.toUnsignedInt(f.v0), 0, Byte.toUnsignedInt(f.v1), 0, Byte.toUnsignedInt(f.v2), 0);
			}
			else for (int i=0; i<b.m_MassSpring.m_CurrentSys.size()-2; i++) {
				mesh.getFaces().addAll(i, 0, i+1, 0, i+2, 0);
			}
			var mv = new MeshView(mesh);
			mv.setMaterial(mat);
			mv.setCullFace(CullFace.NONE);
			mv.setDepthTest(DepthTest.ENABLE);
			if (b.m_MeshSkin == null) mv.setDrawMode(DrawMode.LINE);
			
			var t = new Tooltip("""
					Attach Body %s
					""".formatted(Hash.getVLT(this.m_Name)));
			grp.setOnMouseEntered(evt -> t.show(grp, evt.getScreenX()+10, evt.getScreenY()+10));
			grp.setOnMouseExited(evt -> t.hide());

			
			
			grp.getChildren().add(mv);
			renderItem = grp;
			DamageEditorGUI.planesGroup.getChildren().add(renderItem);
		} else {
//			System.out.println("Hiding body %s".formatted(Hash.getVLT(this.m_Name)));
			DamageEditorGUI.planesGroup.getChildren().remove(renderItem);
			renderItem = null;
		}
	}


	public void updateMorph() {
		renderMesh.getPoints().clear();
		for (var p : m_MassSpring.m_CurrentSys)
			renderMesh.getPoints().addAll(p.pos.x, p.pos.y, p.pos.z);
		
		for (var mt : this.m_MorphTargets) for (int i=0; i<mt.m_MorphDeltas.size(); i++){
			renderMesh.getPoints().set(i*3, new float[] {
					renderMesh.getPoints().get(i*3) + mt.m_MorphDeltas.get(i).x * mt.m_Weight,
					renderMesh.getPoints().get(i*3+1) + mt.m_MorphDeltas.get(i).y * mt.m_Weight,
					renderMesh.getPoints().get(i*3+2) + mt.m_MorphDeltas.get(i).z * mt.m_Weight
			}, 0, 3);
		}
	}
	@Override
	public boolean getRendered() {
		return renderItem != null;
	}
}