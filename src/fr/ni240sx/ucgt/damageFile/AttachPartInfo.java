package fr.ni240sx.ucgt.damageFile;

import java.nio.ByteBuffer;

import fr.ni240sx.ucgt.shared.Hash;

public class AttachPartInfo extends RW{
	int m_Name, m_AttachTo, m_Collision, m_Attribute;
	MaterialFile m_MaterialFile; //TODO add with late pointers stuff
	public AttachPartInfo(ByteBuffer in) {
		super(in);
		m_Name = in.getInt();
		m_AttachTo = in.getInt();
		m_Collision = in.getInt();
		m_Attribute = in.getInt();
		in.getInt(); //MaterialFile*, hopefully it can be random but has to be as thats just gibberish
//		// possible material file pointers
//		// 10827F00 -> most detachable panels, bumpers, doors, hood, trunk -> SkinnedBody ?
//		// 40807F00 -> mirrors, spoiler, ?	-> RigidBody ?
//		// 307C7F00 -> rigidly attached ?	-> RigidChassis ?
//		
//		//sample parts
//		// 484F4F44 484F4F44 484F4F44 D0931820 10827F00
//		// HOOD		HOOD		HOOD	?
//		// 43484153 43415220 00000000 00000000 307C7F00
//		// CHASSIS	CAR
//		
//		//sample flare 00000000 E1114CFD 00000000 00000000 00000000
//		//						MARKER_HEADLIGHT_LEFT

	}
	
	public int getM_Name() {
		return m_Name;
	}
	public void setM_Name(int m_Name) {
		this.m_Name = m_Name;
	}
	public int getM_AttachTo() {
		return m_AttachTo;
	}
	public void setM_AttachTo(int m_AttachTo) {
		this.m_AttachTo = m_AttachTo;
	}
	public int getM_Collision() {
		return m_Collision;
	}
	public void setM_Collision(int m_Collision) {
		this.m_Collision = m_Collision;
	}
	public int getM_Attribute() {
		return m_Attribute;
	}
	public void setM_Attribute(int m_Attribute) {
		this.m_Attribute = m_Attribute;
	}
	public MaterialFile getM_MaterialFile() {
		return m_MaterialFile;
	}
	public void setM_MaterialFile(MaterialFile m_MaterialFile) {
		this.m_MaterialFile = m_MaterialFile;
	}

	@Override
	public String toString() {return "Attach Part Info: "+Hash.getVLT(this.m_Name);}
}