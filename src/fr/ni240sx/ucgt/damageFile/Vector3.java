package fr.ni240sx.ucgt.damageFile;

import java.nio.ByteBuffer;

import fr.ni240sx.ucgt.shared.reflection.PropertyEntryBase.ParserMethod;
import javafx.scene.control.TextField;
import javafx.scene.layout.Region;

public class Vector3 extends RW implements ParserMethod<Vector3>{
	public float x,y,z;
	public Vector3(ByteBuffer in) {
		super(in);
		x = in.getFloat();
		y = in.getFloat();
		z = in.getFloat();
	}
	public float getX() {
		return x;
	}
	public void setX(float x) {
		this.x = x;
	}
	public float getY() {
		return y;
	}
	public void setY(float y) {
		this.y = y;
	}
	public float getZ() {
		return z;
	}
	public void setZ(float z) {
		this.z = z;
	}
	
	@Override
	public String toString() {return "(%.2f ; %.2f ; %.2f)".formatted(x,y,z);}

	@Override
	public Vector3 parse(Region node) {
		var text = ((TextField)node).getText();
		text = text.substring(1, text.length()-2);
		var strings = text.split(";");
		if (strings.length != 3) throw new NumberFormatException("Invalid vector length!");
		x = Float.parseFloat(strings[0].strip());
		y = Float.parseFloat(strings[1].strip());
		z = Float.parseFloat(strings[2].strip());
		return this;
	}
}
