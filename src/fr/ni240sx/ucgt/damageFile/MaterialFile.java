package fr.ni240sx.ucgt.damageFile;

import java.nio.ByteBuffer;
import java.util.HashMap;

import fr.ni240sx.ucgt.shared.Hash;
import fr.ni240sx.ucgt.shared.Utils;

public class MaterialFile extends RW{

	public String m_Name;
	public AttachBody.CMassSpringParams m_MassSpringParams;

	public MaterialFile(ByteBuffer in, HashMap<Integer, Object> pointers) {
		super(in);
		pointers.put(in.position(), this);
		var start = in.position();
		m_Name = Utils.readString(in);
		in.position(start+128);
		Hash.findVLT(m_Name);
		m_MassSpringParams = new AttachBody.CMassSpringParams(in);		
	}

	public String getM_Name() {
		return m_Name;
	}

	public void setM_Name(String m_Name) {
		this.m_Name = m_Name;
	}

	public AttachBody.CMassSpringParams getM_MassSpringParams() {
		return m_MassSpringParams;
	}

	public void setM_MassSpringParams(AttachBody.CMassSpringParams m_MassSpringParams) {
		this.m_MassSpringParams = m_MassSpringParams;
	}	

	@Override
	public String toString() {return "Material File: "+m_Name;}
}
