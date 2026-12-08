package fr.ni240sx.ucgt.shared;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

public class UnknownBlock implements Block {

	@Override
	public BlockType getBlockID() {return BlockType.get(ID);}
	
	public int ID;
	public byte[] data;
	
	public UnknownBlock(ByteBuffer in, int ID) {
		//System.out.println("Unknown block, ID="+Integer.toHexString(Integer.reverseBytes(ID)));
		this.ID = ID;
		var length = in.getInt();
		data = new byte[length];
		in.get(data); //raw data if there's any
	}
	
	@Override
	public byte[] save(int currentPosition) throws IOException {
		
		var arr = new byte [data.length+8];
		
		var buf = ByteBuffer.wrap(arr);
		buf.order(ByteOrder.LITTLE_ENDIAN);
		buf.putInt(ID); 
		buf.putInt(data.length); //length for later
		buf.put(data);
		
		return buf.array();
	}

	@Override
	public String toString() {
		return "%s/%s/%08x".formatted(BlockType.get(ID).name(), bChunkID.get(ID).name(), ID);
	}
}
