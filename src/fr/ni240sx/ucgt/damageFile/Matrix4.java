package fr.ni240sx.ucgt.damageFile;

import java.nio.ByteBuffer;

public class Matrix4 extends RW{
	float[][] matrix = new float[4][4];
	public Matrix4(ByteBuffer in) {
		super(in);
		matrix[0][0] = in.getFloat();
		matrix[0][1] = in.getFloat();
		matrix[0][2] = in.getFloat();
		matrix[0][3] = in.getFloat();
	
		matrix[1][0] = in.getFloat();
		matrix[1][1] = in.getFloat();
		matrix[1][2] = in.getFloat();
		matrix[1][3] = in.getFloat();
		
		matrix[2][0] = in.getFloat();
		matrix[2][1] = in.getFloat();
		matrix[2][2] = in.getFloat();
		matrix[2][3] = in.getFloat();
		
		matrix[3][0] = in.getFloat();
		matrix[3][1] = in.getFloat();
		matrix[3][2] = in.getFloat();
		matrix[3][3] = in.getFloat();
	}
	public float[][] getMatrix() {
		return matrix;
	}
	public void setMatrix(float[][] matrix) {
		this.matrix = matrix;
	}
	public boolean isIdentity() {
		return 1.0f == matrix[0][0] && 1.0f == matrix[1][1] && 1.0f == matrix[2][2] && 1.0f == matrix[3][3] &&
				0.0f == matrix[0][1] && 0.0f == matrix[0][2] && 0.0f == matrix[0][3] &&
				0.0f == matrix[1][0] && 0.0f == matrix[1][2] && 0.0f == matrix[1][3] &&
				0.0f == matrix[2][0] && 0.0f == matrix[2][1] && 0.0f == matrix[2][3] &&
				0.0f == matrix[3][0] && 0.0f == matrix[3][1] && 0.0f == matrix[3][2];
	}
	public boolean isZero() {
		return 0.0f == matrix[0][0] && 0.0f == matrix[1][1] && 0.0f == matrix[2][2] && 0.0f == matrix[3][3] &&
				0.0f == matrix[0][1] && 0.0f == matrix[0][2] && 0.0f == matrix[0][3] &&
				0.0f == matrix[1][0] && 0.0f == matrix[1][2] && 0.0f == matrix[1][3] &&
				0.0f == matrix[2][0] && 0.0f == matrix[2][1] && 0.0f == matrix[2][3] &&
				0.0f == matrix[3][0] && 0.0f == matrix[3][1] && 0.0f == matrix[3][2];
	}
	@Override
	public String toString() {
		if (isIdentity()) return "IDENTITY";
		if (isZero()) return "ZERO";
		return "(%.2f ; %.2f ; %.2f; %.2f)".formatted(matrix[0][0],matrix[0][1],matrix[0][2],matrix[0][3])
			+"\n(%.2f ; %.2f ; %.2f; %.2f)".formatted(matrix[1][0],matrix[1][1],matrix[1][2],matrix[1][3])
			+"\n(%.2f ; %.2f ; %.2f; %.2f)".formatted(matrix[2][0],matrix[2][1],matrix[2][2],matrix[2][3])
			+"\n(%.2f ; %.2f ; %.2f; %.2f)".formatted(matrix[3][0],matrix[3][1],matrix[3][2],matrix[3][3]);}
}