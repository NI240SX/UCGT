package fr.ni240sx.ucgt.damageFile;

import java.nio.ByteBuffer;

public class AttachReplay extends RW {
	public AttachReplay(ByteBuffer in) {
		super(in);
		in.position(in.position()+0x14); //skip all data, first is garbage, rest is zero
		//AttachSystemInPhysics m_AttachmentSystem
	}
//	@Override
//	public RW load(ByteBuffer in) {return new AttachReplay(in);}

	@Override
	public String toString() {return "Attach Replay";}
}