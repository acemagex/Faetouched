package dev.acemagex.handandhearth.data;

/** A block whose station works batches, a vessel: the files are held against how much of a fluid it holds. */
public interface Tank {

    /** In thousandths of a bucket. */
    int holds();
}
