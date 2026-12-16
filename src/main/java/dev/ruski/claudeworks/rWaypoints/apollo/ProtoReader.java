/*
 * Copyright © 2025 moehreag <moehreag@gmail.com> & Contributors
 *
 * This file is part of AxolotlClient (Waypoints Mod).
 *
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU Lesser General Public
 * License as published by the Free Software Foundation; either
 * version 3 of the License, or (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the GNU
 * Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with this program; if not, write to the Free Software Foundation,
 * Inc., 51 Franklin Street, Fifth Floor, Boston, MA  02110-1301, USA.
 *
 * For more information, see the LICENSE file.
 */

package dev.ruski.claudeworks.rWaypoints.apollo;

import java.nio.charset.StandardCharsets;

/**
 * Minimal protobuf wire-format reader, just enough for the few Apollo messages we understand.
 * Avoids bundling the full protobuf runtime.
 */
final class ProtoReader {
	static final int VARINT = 0, FIXED64 = 1, LENGTH_DELIMITED = 2, FIXED32 = 5;

	private final byte[] data;
	private int pos;
	private final int end;
	private int tag;

	ProtoReader(byte[] data) {
		this(data, 0, data.length);
	}

	private ProtoReader(byte[] data, int offset, int length) {
		this.data = data;
		this.pos = offset;
		this.end = offset + length;
	}

	/**
	 * @return false once the message is exhausted
	 */
	boolean next() {
		if (pos >= end) {
			return false;
		}
		tag = (int) readVarint();
		return true;
	}

	int field() {
		return tag >>> 3;
	}

	int wireType() {
		return tag & 7;
	}

	long readVarint() {
		long result = 0;
		for (int shift = 0; shift < 64; shift += 7) {
			if (pos >= end) {
				throw new IllegalStateException("truncated varint");
			}
			byte b = data[pos++];
			result |= (long) (b & 0x7F) << shift;
			if ((b & 0x80) == 0) {
				return result;
			}
		}
		throw new IllegalStateException("malformed varint");
	}

	int readInt32() {
		return (int) readVarint();
	}

	int readSInt32() {
		int n = (int) readVarint();
		return (n >>> 1) ^ -(n & 1);
	}

	boolean readBool() {
		return readVarint() != 0;
	}

	long readFixed64() {
		if (pos + 8 > end) {
			throw new IllegalStateException("truncated fixed64");
		}
		long v = 0;
		for (int i = 0; i < 8; i++) {
			v |= (long) (data[pos++] & 0xFF) << (8 * i);
		}
		return v;
	}

	int readFixed32() {
		if (pos + 4 > end) {
			throw new IllegalStateException("truncated fixed32");
		}
		int v = 0;
		for (int i = 0; i < 4; i++) {
			v |= (data[pos++] & 0xFF) << (8 * i);
		}
		return v;
	}

	double readDouble() {
		return Double.longBitsToDouble(readFixed64());
	}

	float readFloat() {
		return Float.intBitsToFloat(readFixed32());
	}

	// ---- common Apollo types (lunarclient.apollo.common.v1) ----

	/** Color { int32 color = 1; } as ARGB, alpha forced opaque when missing */
	int readColor() {
		int color = 0xFFFFFFFF;
		ProtoReader r = readMessage();
		while (r.next()) {
			if (r.field() == 1) {
				color = r.readInt32();
			} else {
				r.skip();
			}
		}
		return (color >>> 24) == 0 ? color | 0xFF000000 : color;
	}

	/** Uuid { fixed64 high64 = 1; fixed64 low64 = 2; } */
	java.util.UUID readUuid() {
		long high = 0, low = 0;
		ProtoReader r = readMessage();
		while (r.next()) {
			switch (r.field()) {
				case 1 -> high = r.readFixed64();
				case 2 -> low = r.readFixed64();
				default -> r.skip();
			}
		}
		return new java.util.UUID(high, low);
	}

	/** Location { string world = 1; double x = 2; double y = 3; double z = 4; } */
	ApolloLocation readLocation() {
		String world = "";
		double x = 0, y = 0, z = 0;
		ProtoReader r = readMessage();
		while (r.next()) {
			switch (r.field()) {
				case 1 -> world = r.readString();
				case 2 -> x = r.readDouble();
				case 3 -> y = r.readDouble();
				case 4 -> z = r.readDouble();
				default -> r.skip();
			}
		}
		return new ApolloLocation(world, x, y, z);
	}

	/** BlockLocation { string world = 1; sint32 x = 2; sint32 y = 3; sint32 z = 4; } */
	ApolloLocation readBlockLocation() {
		String world = "";
		int x = 0, y = 0, z = 0;
		ProtoReader r = readMessage();
		while (r.next()) {
			switch (r.field()) {
				case 1 -> world = r.readString();
				case 2 -> x = r.readSInt32();
				case 3 -> y = r.readSInt32();
				case 4 -> z = r.readSInt32();
				default -> r.skip();
			}
		}
		return new ApolloLocation(world, x, y, z);
	}

	/** reads a message whose only interesting field is string #1 (names / ids) */
	String readFirstString() {
		String s = "";
		while (next()) {
			if (field() == 1 && wireType() == LENGTH_DELIMITED) {
				s = readString();
			} else {
				skip();
			}
		}
		return s;
	}

	private int readLength() {
		int len = (int) readVarint();
		if (len < 0 || pos + len > end) {
			throw new IllegalStateException("bad length " + len);
		}
		return len;
	}

	byte[] readBytes() {
		int len = readLength();
		byte[] out = new byte[len];
		System.arraycopy(data, pos, out, 0, len);
		pos += len;
		return out;
	}

	String readString() {
		int len = readLength();
		String s = new String(data, pos, len, StandardCharsets.UTF_8);
		pos += len;
		return s;
	}

	ProtoReader readMessage() {
		int len = readLength();
		ProtoReader sub = new ProtoReader(data, pos, len);
		pos += len;
		return sub;
	}

	void skip() {
		switch (wireType()) {
			case VARINT -> readVarint();
			case FIXED64 -> advance(8);
			case LENGTH_DELIMITED -> advance(readLength());
			case FIXED32 -> advance(4);
			default -> throw new IllegalStateException("unsupported wire type " + wireType());
		}
	}

	private void advance(int n) {
		if (pos + n > end) {
			throw new IllegalStateException("truncated field");
		}
		pos += n;
	}
}
