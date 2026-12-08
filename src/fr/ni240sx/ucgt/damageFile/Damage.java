package fr.ni240sx.ucgt.damageFile;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.HashMap;

import fr.ni240sx.ucgt.damageFile.AttachBody.CMassSpring;
import fr.ni240sx.ucgt.damageFile.AttachBody.CMassSpring.tAngleSpring;
import fr.ni240sx.ucgt.damageFile.AttachBody.CMassSpring.tParticle;
import fr.ni240sx.ucgt.damageFile.AttachBody.CMassSpring.tSpring;
import fr.ni240sx.ucgt.damageFile.AttachBody.eMeshSkin;
import fr.ni240sx.ucgt.shared.Block;
import fr.ni240sx.ucgt.shared.BlockType;
import fr.ni240sx.ucgt.shared.Hash;
import fr.ni240sx.ucgt.shared.Utils;


public class Damage implements Block {
	
	public static final boolean DEBUG = false;
	
	public static final int X=0;
	public static final int Y=1;
	public static final int Z=2;
	public static final int W=3;

	public static final int U=0;
	public static final int V=1;

	public static final int R=0;
	public static final int G=1;
	public static final int B=2;
	public static final int A=3;
	
	
	public AttachCollisionPlane[] m_CollisionMorphPlanes;
	public String m_CarName;
	
	//AttachSystemInPhysics
	public CGrowableArray<AttachTParam> m_AttachTParams;
	
	//AttachSystem
	public CGrowableArray<AttachBody> m_ActiveBodies; //CGrowableArray<AttachBody*>
	public CGrowableArray<AttachBody> m_Bodies; //CGrowableArray<AttachBody*>
	public CGrowableArray<AttachSocket> m_Sockets; //CGrowableArray<AttachSocket*>
	//AttachSystem->AttachPartInfoDB mPartDB
	public CGrowableArray<AttachPartInfo> m_PartInfos;
	public CGrowableArray<MaterialFile> m_MaterialFiles; //CGrowableArray<MaterialFile*>
	public CGrowableArray<AttachMarkerInfo> m_MarkerInfos;

	public CollisionEnvironment m_CollisionEnv;
	public AttachReplay m_Replay;
	
	private AttachBody m_MainBody, m_MainBodyFFD; //TODO
	private AttachCollisionGeomBB m_CollisionGeomBB;
	
	@Override
	public BlockType getBlockID() {return BlockType.Damage;}

	public Damage(ByteBuffer in) {
		//BIN BLOCK ID 0D460300
		
		in.order(ByteOrder.LITTLE_ENDIAN);
		
		//(*mem_image->__vt->StartHeader)(mem_image);		
		//mem_image->m_bChunk == in.position()-4
		
		var blockLength = in.getInt(); //starts like a bChunk
		var blockStart = in.position();

		//mem_image->m_HeaderSize
		var m_HeaderSize = in.getInt(); //includes bChunk header
		//mem_image->m_DataSize
		var m_DataSize = in.getInt();
		//mem_image->m_TotalSize
		var m_TotalSize = in.getInt(); //blockLength+8

		//START OF (*mem_image->__vt->ProcessMem)(mem_image,&attach_system->_DataStart,0x3e0);

		//DataMarker _DataStart @0x6f0
		in.getInt(); //0
		in.position(in.position() + 12); //skip AA padding

		//DataMarker _StateStart
		in.getInt(); //0
		in.position(in.position() + 12); //skip AA padding
		
		//bMatrix4 mMainBodyTransform
		in.position(in.position() + 64); //skip AA padding
		
		var lastPos = in.position();
		m_CarName = Utils.readString(in);
		Hash.findVLT(m_CarName);
		if (DEBUG) System.out.println("DAMAGE: "+m_CarName);
		in.position(lastPos + 32);
		
//		var mUpdated = 
				in.get(); //mUpdated = 0
//		var mLoaded = 
				in.get();  //mLoaded = 1
//		var mEnabled = 
				in.get(); //mEnabled = 1
//		var mDisableDamageUnunsed = 
				in.get(); //0xAA
		in.getFloat(); //mTime = 0
		in.getFloat(); //mDeltaTime = 8988883C / 0.0166666675359011
		in.getFloat(); //mOldDamageLevel = 0
		
//		lastPos = in.position();
		in.getFloat(); //mDamageLevel = 0
		for (int i=0; i<25; i++) in.getFloat(); //mMorphTargetWeights
		for (int i=0; i<25; i++) in.getFloat(); //mMorphTargetDamageLevels
		in.getInt(); //mCollisionIndex
		
		//DataMarker _StateEnd
		in.getInt(); //0 
//		in.position(lastPos + 212);
//		lastPos = in.position();
		in.position(in.position() + 12); //skip AA padding
		
		in.getInt(); //mIDUnused = 0xAAAAAAAA
		
//		in.position(lastPos + 16); //skip AA padding
		
		
		//CGrowableArray<AttachTParam> m_AttachTParams
		m_AttachTParams = new CGrowableArray<>(in); //62
		
		
		in.getInt(); //mAttachTParamsNum = 0
		in.position(in.position()+600); //mPartMap = int[150], FEFFFFFF padding
		
		//POSITION 992/0x3e0 (+20/0x14 header = 1012/3F4 total)
		//END OF (*mem_image->__vt->ProcessMem)(mem_image,&attach_system->_DataStart,0x3e0);
		
		
		//START OF (*mem_image->__vt->ProcessMem)(mem_image,&(attach_system->__inherit_0)._DataStart,0x69c);
		
		//DataMarker _DataStart @0x4
		in.getInt(); //0
		in.position(in.position() + 12); //skip AA padding
		
		//DataMarker _StateStart
		in.getInt(); //0
		in.position(in.position() + 12); //skip AA padding
		
		in.getFloat(); //m_GlobalTime = 0
		in.get(); //m_Paused = 0
		in.get(); //m_ZAxisUp = 0
		in.get(); //m_NeedPostMorph = 0
		in.get(); //AA pad
		//in.getInt(); //000000AA
//		lastPos = in.position();
		in.getInt(); //m_NextAllowableRollSocketBreakTimer = 0
		
		in.get(); //m_PartDetachOccurred
		in.get(); //m_HoodBlownDetach
		in.get(); //m_DebugUsedBreakLatches
		in.get(); //m_DebugUsedBreakAllParts
		
		in.getFloat(); //bVector3Packed mCarVelocity
		in.getFloat(); //bVector3Packed mCarVelocity
		in.getFloat(); //bVector3Packed mCarVelocity

		//DataMarker _StateEnd
		in.getInt(); //0
//		in.position(lastPos + 24); //skip 00 padding
		in.position(in.position() + 12); //skip AA padding
		

		//CGrowableArray<AttachBody *> mActiveBodies
		m_ActiveBodies = new CGrowableArray<>(in); //33
		//CGrowableArray<AttachBody *> mBodies
		m_Bodies = new CGrowableArray<>(in); //33
		//CGrowableArray<AttachSockets *> mSockets
		m_Sockets = new CGrowableArray<>(in); //34
		
		in.getInt(); //AttachBody* m_MainBody, gibberish pointer most likely 
		in.getInt(); //AttachBody* m_MainBodyFFD
		in.getInt(); //AttachCollisionGeomBB* m_CollisionGeomBB
		in.getInt(); //CCollisionEnvironment* m_CollisionEnv
		
		//AttachCollisionPlane[25] m_CollisionMorphPlanes -> structure unknown
		//m_CollisionMorphPlanes = new float[375]; //=125*3
//				for (int i=0;i<375;i++) m_CollisionMorphPlanes[i] = in.getFloat();
		m_CollisionMorphPlanes = new AttachCollisionPlane[25];
		for (int i=0; i<25; i++) m_CollisionMorphPlanes[i] = new AttachCollisionPlane(in);
//		in.getInt(); //0

		
//		System.out.println("second hashed stuff header at "+(in.position()));
		// SECOND HASHED STUFF HEADER ==> MPOINTS ?
		//AttachPartInfoDB mPartDB
		//		CGrowableArray<AttachPartInfo> m_PartInfos
		m_PartInfos = new CGrowableArray<>(in); //82
		//		CGrowableArray<MaterialFile *> m_MaterialFiles
		m_MaterialFiles = new CGrowableArray<>(in); //3
		//		CGrowableArray<AttachMarkerInfo> m_MarkerInfos
		m_MarkerInfos = new CGrowableArray<>(in); //31
		//AttachPartInfoDB mPartDB END

		in.getInt(); //AttachReplay * m_Replay
		
		//POSITION 1692/0x69C (= 2704/0xA90 total)
		//END OF (*mem_image->__vt->ProcessMem)(mem_image,&(attach_system->__inherit_0)._DataStart,0x69c);
		
		if (in.position() != m_HeaderSize) System.err.println("MemImage Error: Reader at %d, expected %d".formatted(in.position(), m_HeaderSize));
		
		var pointers = new HashMap<Integer,Object>();
		
		//bVar13 = (*mem_image->__vt->StartData)(mem_image);
		
		
		//lol this is like havok but shittier
		//next steps
		m_Bodies.readPointers(in); //populated
		m_ActiveBodies.readPointers(in); //AAAAAAAA
		m_AttachTParams.read(in, () -> new AttachTParam(in)); //AAAAAAAA
		m_Sockets.readPointers(in); //populated
		
		Utils.skipAlignment(in, 0x10);
//		//0x10 alignment
//		while(in.getInt()==0x0C0C0C0C);
//		in.position(in.position()-4);

		m_CollisionGeomBB = new AttachCollisionGeomBB(in);
				
		Utils.skipAlignment(in, 0x10);
//		//0x10 alignment
//		while(in.getInt()==0x0C0C0C0C);
//		in.position(in.position()-4);
		
		m_CollisionEnv = new CollisionEnvironment(in);
		m_Replay = new AttachReplay(in);
		
//		System.out.println("damage parts table at "+(in.position()));
		if (DEBUG) System.out.println("Part Infos at %d".formatted(in.position()));
		m_PartInfos.read(in, () -> new AttachPartInfo(in));
		if (DEBUG) for (var m : m_PartInfos) System.out.println(Hash.getVLT(m.m_Name) + " (attach to "+Hash.getVLT(m.m_AttachTo)+", collision name=" + Hash.getVLT(m.m_Collision)+")");

		
		//then markers and actual data for shit i guess
		/*
		 * EVO X : 62 markers and attachments (31 markers 2 populated attachments)
		 * M3 E92 : 31 markers 2 populated attachments
		 * TRFSML : 29 markers 2 populated attachments (no HEADLIGHTHAL)
		 * COPMID : 31 markers 2 populated attachments
		 */
		
		m_MaterialFiles.readPointers(in);

		if (DEBUG) System.out.println("Marker Infos at %d".formatted(in.position()));
		m_MarkerInfos.read(in, () -> new AttachMarkerInfo(in));
		if (DEBUG) for (var m : m_MarkerInfos) System.out.println(Hash.getVLT(m.m_HashName) + " (slot id=" + m.m_SlotID + ", attach to "+Hash.getVLT(m.m_AttachTo)+")");

		if (DEBUG) System.out.println("Material Files at %d".formatted(in.position()));
		m_MaterialFiles.alignRead(in, () -> new MaterialFile(in, pointers));
		if (DEBUG) for (var m : m_MaterialFiles) System.out.println(m.m_Name);
		Utils.skipAlignment(in, 0x10);
//		//alignment
//		while(in.getInt()==0x0C0C0C0C);
//		in.position(in.position()-4);

		if (DEBUG) System.out.println("Bodies at %d".formatted(in.position()));
		m_Bodies.read(in, () -> new AttachBody(in, pointers));
		if (DEBUG) for (var m : m_Bodies) System.out.println(Hash.getVLT(m.m_Name));

		Utils.skipAlignment(in, 0x10);
//		//alignment
//		while(in.getInt()==0x0C0C0C0C);
//		in.position(in.position()-4);

		if (DEBUG) System.out.println("Sockets at %d".formatted(in.position()));
		m_Sockets.read(in, () -> new AttachSocket(in, pointers));
		if (DEBUG) for (var m : m_Sockets) System.out.println(Hash.getVLT(m.m_Name) + " (parent=" +Hash.getVLT(m.m_ParentName) + ", child="+Hash.getVLT(m.m_ChildName)+")");

		if (DEBUG) System.out.println("Bodies data at %d".formatted(in.position()));
		for (var b : m_Bodies) {
			if (DEBUG) System.out.println("Body %s data at %d".formatted(Hash.getVLT(b.m_Name), in.position()));
			in.position(in.position() + (b.m_ParentSocketsNum << 2)); //skip pointers read; << to fix signed/unsigned issues
			in.position(in.position() + (b.m_ChildrenNum << 2)); //skip pointers read
			in.position(in.position() + (b.m_SocketsNum << 2)); //skip pointers read
			b.m_MorphParticleBBMin.read(in, () -> new Vector3(in));
			b.m_MorphParticleBBMax.read(in, () -> new Vector3(in));
			b.m_MorphTargets.readPointers(in);
			if (b.m_MassSpring_ptr != 0) {
				var s = new CMassSpring(in, pointers);
				b.m_MassSpring = s;
				if (DEBUG) System.out.println("\tMass Spring at %d".formatted(in.position()));

				s.m_CurrentSys = new ArrayList<>();
				for (int i=0; i<s.m_ParticleCnt; i++) s.m_CurrentSys.add(new tParticle(in));
				s.m_ParticleSysReset = new ArrayList<>();
				for (int i=0; i<s.m_ParticleCnt; i++) s.m_ParticleSysReset.add(new tParticle(in));

				s.m_Spring = new ArrayList<>();
				for (int i=0; i<s.m_SpringCnt; i++) s.m_Spring.add(new tSpring(in));
				s.m_SpringReset = new ArrayList<>();
				for (int i=0; i<s.m_SpringCnt; i++) s.m_SpringReset.add(new tSpring(in));

				s.m_AngleSpring = new ArrayList<>();
				for (int i=0; i<s.m_AngleSpringCnt; i++) s.m_AngleSpring.add(new tAngleSpring(in));
				s.m_AngleSpringReset = new ArrayList<>();
				for (int i=0; i<s.m_AngleSpringCnt; i++) s.m_AngleSpringReset.add(new tAngleSpring(in));	
			}
			if (DEBUG) System.out.println("\tMorph targets at %d".formatted(in.position()));
//			for (int i=0; i< b.m_MorphTargets.m_nSize; i++) {
			while(true) {
				if (Hash.getVLT(in.getInt(in.position()), null) == null || in.getInt(in.position()) == 0) break; //FIXME why do i need this workaround ??? it cannot work properly everytime...
				var mt = b.new AttachMorphTarget(in);
				b.m_MorphTargets.add(mt);
				if (DEBUG) System.out.println("\t- "+Hash.getVLT(mt.m_Name));
				mt.m_MorphDeltas = new ArrayList<>();
				for (int j=0; j < Byte.toUnsignedInt(mt.m_ParticleNum); j++) mt.m_MorphDeltas.add(new Vector3(in));
			}
			if (b.m_MeshSkin_ptr != 0) {
				if (DEBUG) System.out.println("\tMesh skin at %d".formatted(in.position()));
				var ms = new eMeshSkin(in, pointers);
				b.m_MeshSkin = ms;
				//TODO
				if (DEBUG) System.out.println("\tMesh skin faces at %d".formatted(in.position()));
//				in.position(in.position() + ms.m_NumFaces*4);
				ms.m_Faces = new ArrayList<>();
				for (int i=0; i<ms.m_NumFaces; i++) ms.m_Faces.add(ms.new eMeshSkinControlFace(in));
				Utils.skipAlignment(in, 0x10);
//				in.position(in.position() + (ms.m_NumFaces << 6));
				ms.m_SkinInversePoseMatrixPallete = new ArrayList<>();
				for (int i=0; i<ms.m_NumFaces; i++) ms.m_SkinInversePoseMatrixPallete.add(new Matrix4(in));
				Utils.skipAlignment(in, 0x10);
				in.position(in.position() + (ms.m_NumFaces << 6)); //OK, m_SkinMatrixPallete is empty (Matrix4, unallocated)
				Utils.skipAlignment(in, 0x10);
				in.position(in.position() + (ms.m_NumFaces << 4)); //OK, m_DamageAmountsPallete is empty (Vector4, xyz unallocated, w 0)
			}
		}
		m_CollisionEnv.m_Spheres.read(in, () -> m_CollisionEnv.new tSphere(in));
		m_CollisionEnv.m_Boxes.read(in, () -> m_CollisionEnv.new tBox(in));
		
		
		//large spot of 0x00000000 afterwards
		
		
		
		//only after that there seems to be specific data about parts that's not just headers
		//stuff has variable length, spots of 0x00000000 are either padding between parts or part of the parts
		//this data is probably kinds of meshes or smth
		//first part in 72720 (hood ?) (padding starts in 72192)
		//second in 82704 (bumper front ?)
		//etc
		//damage definition for the whole ass car in 125776 or 125784
		
		//TODO
		//FIXME
		//REFERENCE POINTERS STILL NEEDED!
		//SOME REFERENCES AT IMPORT, ALL AT EXPORT
		
		if (in.position() != m_HeaderSize + m_DataSize) System.err.println("MemImage Error: Reader at %d, expected %d".formatted(in.position(), m_HeaderSize + m_DataSize));

		if (DEBUG) System.out.println("References at "+in.position());
		m_MainBody = (AttachBody) getPointer(in, m_HeaderSize, pointers);
		m_MainBodyFFD = (AttachBody) getPointer(in, m_HeaderSize, pointers);
		in.position(in.position()+4); //m_Bodies pData
		in.position(in.position()+4*m_Bodies.m_nSize); //m_Bodies array data (pointers)

		in.position(in.position()+4); //m_ActiveBodies pData
		in.position(in.position()+4*m_ActiveBodies.m_nSize); //m_ActiveBodies array data (pointers)
		
		in.position(in.position()+4); //m_AttachTParams pData

		in.position(in.position()+4); //m_Sockets pData
		in.position(in.position()+4*m_Sockets.m_nSize); //m_Sockets array data (pointers)

		in.position(in.position()+4); //m_CollisionGeomBB

		in.position(in.position()+4); //m_CollisionEnv
		in.position(in.position()+4); //m_Replay

		//mPartDB
		in.position(in.position()+4); //m_PartInfos
		in.position(in.position()+4); //m_MaterialFiles pData
		in.position(in.position()+4*m_MaterialFiles.m_nSize); //m_MaterialFiles array data (pointers)
		in.position(in.position()+4); //m_MarkerInfos pData
		
		for (var i : m_PartInfos) {
			if (DEBUG) System.out.println("Resolving pointers on part %s".formatted(Hash.getVLT(i.m_Name)));
			i.m_MaterialFile = (MaterialFile) getPointer(in, m_HeaderSize, pointers); 
			//TODO allow stuff like this to be managed properly in the editor (assign material from a combo box or smth)
		}
		
//		try {
		for (var b : m_Bodies) {
			if (DEBUG) System.out.println("Resolving pointers on body %s".formatted(Hash.getVLT(b.m_Name)));
			b.resolvePointers(in, m_HeaderSize, pointers, this);
		}
		
		for (var s : m_Sockets) {
			s.m_Child.m_Body = (AttachBody) getPointer(in, m_HeaderSize, pointers);
			s.m_Parent.m_Body = (AttachBody) getPointer(in, m_HeaderSize, pointers);
			s.m_BreakInsteadSocket = (AttachSocket) getPointer(in, m_HeaderSize, pointers);
			s.m_DamageTargetSocket = new AttachSocket[3];
			s.m_DamageTargetSocket[0] = (AttachSocket) getPointer(in, m_HeaderSize, pointers); //wtf
			s.m_DamageTargetSocket[0] = (AttachSocket) getPointer(in, m_HeaderSize, pointers);
			s.m_DamageTargetSocket[1] = (AttachSocket) getPointer(in, m_HeaderSize, pointers);
			s.m_DamageTargetSocket[2] = (AttachSocket) getPointer(in, m_HeaderSize, pointers);
			s.m_BreakAfterSocket = new AttachSocket[3];
			s.m_BreakAfterSocket[0] = (AttachSocket) getPointer(in, m_HeaderSize, pointers); //wtf
			s.m_BreakAfterSocket[0] = (AttachSocket) getPointer(in, m_HeaderSize, pointers);
			s.m_BreakAfterSocket[1] = (AttachSocket) getPointer(in, m_HeaderSize, pointers);
			s.m_LinkDamageLevelSocket = (AttachSocket) getPointer(in, m_HeaderSize, pointers);	
		}

		
//		in.position(in.position()+4); //array ptr
		getPointer(in, m_HeaderSize, pointers);
		in.position(in.position()+4*m_CollisionEnv.m_Spheres.m_nSize); //array data (pointers)
		
//		in.position(in.position()+4); //array ptr
		getPointer(in, m_HeaderSize, pointers);
		in.position(in.position()+4*m_CollisionEnv.m_Boxes.m_nSize); //array data (pointers)

		if (in.position() != m_TotalSize) System.err.println("MemImage Error: Reader at %d, expected %d".formatted(in.position(), m_TotalSize));

		
//		} catch (Exception e) {
//			e.printStackTrace();
//		}
		
		
		in.position(blockStart+blockLength);
	}

	public static Object getPointer(ByteBuffer in, int m_HeaderSize, HashMap<Integer, Object> pointers) {
		return getPointer(in.getInt(), m_HeaderSize, pointers);
	}
	public static Object getPointer(int val, int m_HeaderSize, HashMap<Integer, Object> pointers) {
		if (val == 0) {
//			System.out.println("Getting pointer: nullptr");
			return null;
		}
		var obj = pointers.get(m_HeaderSize+val-1);
//		System.out.println("Getting pointer for "+(m_HeaderSize+val-1)+": "+(obj == null ? null : obj));
		return obj;
	}
	
	@Override
	public byte[] save(int currentPosition) throws IOException, InterruptedException {
		// TODO Auto-generated method stub
		return null;
	}

	
	public static class AttachCollisionGeomBB{
		Vector3 m_BBMin, m_BBMax;
		public AttachCollisionGeomBB(ByteBuffer in) {
			//a float array that's always -.5; -.5; -.5; .5; .5; .5
			m_BBMin = new Vector3(in);
			m_BBMax = new Vector3(in);
		}
		public Vector3 getM_BBMin() {
			return m_BBMin;
		}
		public void setM_BBMin(Vector3 m_BBMin) {
			this.m_BBMin = m_BBMin;
		}
		public Vector3 getM_BBMax() {
			return m_BBMax;
		}
		public void setM_BBMax(Vector3 m_BBMax) {
			this.m_BBMax = m_BBMax;
		}
		
	}
	
	
	public AttachCollisionPlane[] getM_CollisionMorphPlanes() {
		return m_CollisionMorphPlanes;
	}
	public void setM_CollisionMorphPlanes(AttachCollisionPlane[] m_CollisionMorphPlanes) {
		this.m_CollisionMorphPlanes = m_CollisionMorphPlanes;
	}
	public String getM_CarName() {
		return m_CarName;
	}
	public void setM_CarName(String m_CarName) {
		this.m_CarName = m_CarName;
	}
	public CGrowableArray<AttachTParam> getM_AttachTParams() {
		return m_AttachTParams;
	}
	public void setM_AttachTParams(CGrowableArray<AttachTParam> m_AttachTParams) {
		this.m_AttachTParams = m_AttachTParams;
	}
	public CGrowableArray<AttachBody> getM_ActiveBodies() {
		return m_ActiveBodies;
	}
	public void setM_ActiveBodies(CGrowableArray<AttachBody> m_ActiveBodies) {
		this.m_ActiveBodies = m_ActiveBodies;
	}
	public CGrowableArray<AttachBody> getM_Bodies() {
		return m_Bodies;
	}
	public void setM_Bodies(CGrowableArray<AttachBody> m_Bodies) {
		this.m_Bodies = m_Bodies;
	}
	public CGrowableArray<AttachSocket> getM_Sockets() {
		return m_Sockets;
	}
	public void setM_Sockets(CGrowableArray<AttachSocket> m_Sockets) {
		this.m_Sockets = m_Sockets;
	}
	public CGrowableArray<AttachPartInfo> getM_PartInfos() {
		return m_PartInfos;
	}
	public void setM_PartInfos(CGrowableArray<AttachPartInfo> m_PartInfos) {
		this.m_PartInfos = m_PartInfos;
	}
	public CGrowableArray<MaterialFile> getM_MaterialFiles() {
		return m_MaterialFiles;
	}
	public void setM_MaterialFiles(CGrowableArray<MaterialFile> m_MaterialFiles) {
		this.m_MaterialFiles = m_MaterialFiles;
	}
	public CGrowableArray<AttachMarkerInfo> getM_MarkerInfos() {
		return m_MarkerInfos;
	}
	public void setM_MarkerInfos(CGrowableArray<AttachMarkerInfo> m_MarkerInfos) {
		this.m_MarkerInfos = m_MarkerInfos;
	}
	public CollisionEnvironment getM_CollisionEnv() {
		return m_CollisionEnv;
	}
	public void setM_CollisionEnv(CollisionEnvironment m_CollisionEnv) {
		this.m_CollisionEnv = m_CollisionEnv;
	}
	public AttachReplay getM_Replay() {
		return m_Replay;
	}
	public void setM_Replay(AttachReplay m_Replay) {
		this.m_Replay = m_Replay;
	}
	public AttachCollisionGeomBB getM_CollisionGeomBB() {
		return m_CollisionGeomBB;
	}
	public void setM_CollisionGeomBB(AttachCollisionGeomBB m_CollisionGeomBB) {
		this.m_CollisionGeomBB = m_CollisionGeomBB;
	}
	public AttachBody getM_MainBody() {
		return m_MainBody;
	}
	public void setM_MainBody(AttachBody m_MainBody) {
		this.m_MainBody = m_MainBody;
	}
	public AttachBody getM_MainBodyFFD() {
		return m_MainBodyFFD;
	}
	public void setM_MainBodyFFD(AttachBody m_MainBodyFFD) {
		this.m_MainBodyFFD = m_MainBodyFFD;
	}
	@Override
	public String toString() {return "Damage: "+this.m_CarName;}
}

abstract class RW{
//	public abstract RW load(ByteBuffer in);
	public RW(@SuppressWarnings("unused") ByteBuffer in) {}
}

interface ReaderMethod<t>{
	public abstract t read();
}
interface SaverMethod<t>{
	public abstract void save(t dat);
}