package fr.ni240sx.ucgt.damageFile;

import java.nio.ByteBuffer;

import fr.ni240sx.ucgt.shared.Hash;
import fr.ni240sx.ucgt.shared.Utils;

public class AttachMarkerInfo extends RW{
	String m_Name;
	int m_HashName;
	int m_AttachTo; //vlt hash eg BUMPER_REAR, TRUNK, CAR
	int m_PartID;
	String m_SlotID;
	int m_ParamIndexL = -1;
	int m_ParamIndexR = -1;
	int m_BodyIndex = -1;
	int m_AttachToBodyIndex;
	int m_SocketIndex = -1;
	
	public AttachMarkerInfo(ByteBuffer in) {
		super(in);
//		System.out.println("marker at "+(in.position()));
		var start = in.position();
		m_Name = Utils.readString(in);
		Hash.findVLT(m_Name);
		in.position(start+128);

		m_HashName = in.getInt();
		m_AttachTo = in.getInt(); //vlt hash eg BUMPER_REAR, TRUNK, CAR
		m_PartID = in.getInt();
		start = in.position();
		m_SlotID = Utils.readString(in);
		in.position(start+128);
		Hash.findVLT(m_SlotID);

		m_ParamIndexL = in.getInt(); //-1
		m_ParamIndexR = in.getInt();	//-1
		m_BodyIndex = in.getInt();	//-1 if light else a number eg 29
		m_AttachToBodyIndex = in.getInt();	//varies, always used
		m_SocketIndex = in.getInt();	//-1 if light else a number eg 30
	}

	public String getM_Name() {
		return m_Name;
	}

	public void setM_Name(String m_Name) {
		this.m_Name = m_Name;
	}

	public int getM_HashName() {
		return m_HashName;
	}

	public void setM_HashName(int m_HashName) {
		this.m_HashName = m_HashName;
	}

	public int getM_AttachTo() {
		return m_AttachTo;
	}

	public void setM_AttachTo(int m_AttachTo) {
		this.m_AttachTo = m_AttachTo;
	}

	public int getM_PartID() {
		return m_PartID;
	}

	public void setM_PartID(int m_PartID) {
		this.m_PartID = m_PartID;
	}

	public String getM_SlotID() {
		return m_SlotID;
	}

	public void setM_SlotID(String m_SlotID) {
		this.m_SlotID = m_SlotID;
	}

	public int getM_ParamIndexL() {
		return m_ParamIndexL;
	}

	public void setM_ParamIndexL(int m_ParamIndexL) {
		this.m_ParamIndexL = m_ParamIndexL;
	}

	public int getM_ParamIndexR() {
		return m_ParamIndexR;
	}

	public void setM_ParamIndexR(int m_ParamIndexR) {
		this.m_ParamIndexR = m_ParamIndexR;
	}

	public int getM_BodyIndex() {
		return m_BodyIndex;
	}

	public void setM_BodyIndex(int m_BodyIndex) {
		this.m_BodyIndex = m_BodyIndex;
	}

	public int getM_AttachToBodyIndex() {
		return m_AttachToBodyIndex;
	}

	public void setM_AttachToBodyIndex(int m_AttachToBodyIndex) {
		this.m_AttachToBodyIndex = m_AttachToBodyIndex;
	}

	public int getM_SocketIndex() {
		return m_SocketIndex;
	}

	public void setM_SocketIndex(int m_SocketIndex) {
		this.m_SocketIndex = m_SocketIndex;
	}

	@Override
	public String toString() {return "Attach Marker Info: "+this.m_Name;}

}