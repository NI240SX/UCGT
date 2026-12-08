package fr.ni240sx.ucgt.damageFile;

import java.nio.ByteBuffer;

public class AttachTParam extends RW{
	short short1,short2,short3,short4;
	Matrix4 matrix2;
	public AttachTParam(ByteBuffer in) {
		super(in);
//		in.position(in.position()+0x48); //empty by default
		//AttachTParam ?
		short1=in.getShort(); //indices likely shared across parts, reminds of material binding in car models, first index 0xFFFF and others 0 for marker
		short2=in.getShort(); //
		short3=in.getShort(); //
		short4=in.getShort(); //indices, sometimes 0xFFFF
		
		
		//matrix2 (wack ass, not normalized or anything, always changes, filled with 0 if marker)
		matrix2 = new Matrix4(in);

	}

	@Override
	public String toString() {return "Attach T Param";}
	
	
	public short getShort1() {
		return short1;
	}
	public void setShort1(short short1) {
		this.short1 = short1;
	}
	public short getShort2() {
		return short2;
	}
	public void setShort2(short short2) {
		this.short2 = short2;
	}
	public short getShort3() {
		return short3;
	}
	public void setShort3(short short3) {
		this.short3 = short3;
	}
	public short getShort4() {
		return short4;
	}
	public void setShort4(short short4) {
		this.short4 = short4;
	}
	public Matrix4 getMatrix2() {
		return matrix2;
	}
	public void setMatrix2(Matrix4 matrix2) {
		this.matrix2 = matrix2;
	}

}
