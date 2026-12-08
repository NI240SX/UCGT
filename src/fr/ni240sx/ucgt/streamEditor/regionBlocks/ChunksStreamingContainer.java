package fr.ni240sx.ucgt.streamEditor.regionBlocks;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;

import fr.ni240sx.ucgt.shared.Block;
import fr.ni240sx.ucgt.shared.BlockType;

public class ChunksStreamingContainer extends ArrayList<Block> implements Block {
	private static final long serialVersionUID = 4538073692242700637L;

	@Override
	public BlockType getBlockID() {return BlockType.VisibleSections;}
	
	public VisibleSectionBoundaries boundaries;
	public ChunksElevPolys elevationPolys;
	public DrivableScenerySections drivableScenerySection;
	
	public ChunksStreamingContainer(ByteBuffer in) throws Exception {
		var blockLength = in.getInt();
		var blockStart = in.position();
		Block block;
		
		if (Block.debug) System.out.println("\\/- Sub-blocks in ChunksStreamingContainer -\\/");
		while(in.position() < blockStart+blockLength) {
			if ((block = Block.read(in)) != null) this.add(block);
		}
		if (Block.debug) System.out.println("/\\- Sub-blocks in ChunksStreamingContainer -/\\");
		
		// if there's more than one block only the last one is taken into account
		for (var b : this) {
			switch (b.getBlockID()) {
			case VisibleSections_Boundaries:
				boundaries = (VisibleSectionBoundaries) b;
				break;
			case ChunksElevationRules:
				elevationPolys = ((ChunksElevPolys)b);
				break;
			case VisibleSections_Relations:
				drivableScenerySection = ((DrivableScenerySections)b);
				break;
			default:
				break;
			}
		}
	}

	@Override
	public byte[] save(int currentPosition) throws IOException, InterruptedException {
		var out = new ByteArrayOutputStream();

		var buf = ByteBuffer.wrap(new byte[8]);
		buf.order(ByteOrder.LITTLE_ENDIAN);
		buf.putInt(getBlockID().getKey());
		buf.putInt(-1); //length for later

		out.write(buf.array());
		
		for (var b : this) {
			out.write(b.save(out.size()));
		}

		buf = ByteBuffer.wrap(new byte[4]);
		buf.order(ByteOrder.LITTLE_ENDIAN);
		buf.putInt(out.size()-8);

//		out.write(buf.array(), 4, 4); //write correct size
		
		var arr = out.toByteArray();
		arr[4] = buf.array()[0];
		arr[5] = buf.array()[1];
		arr[6] = buf.array()[2];
		arr[7] = buf.array()[3]; //writes the correct size
		return arr;	
	}
}
