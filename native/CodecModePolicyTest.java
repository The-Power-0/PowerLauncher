package com.omeda.arc;
public final class CodecModePolicyTest {
    private static void check(boolean value){if(!value)throw new AssertionError();}
    public static void main(String[] args){
        CodecModePolicy p=new CodecModePolicy();
        check(!p.forceAsync(false,28));
        check(p.forceAsync(true,28)&&p.forceAsync(true,24));
        check(!p.forceAsync(true,31)&&!p.forceAsync(true,23));
        check(!p.reject(false)&&p.forceAsync(true,28));
        check(p.reject(true)&&!p.forceAsync(true,28));
        p.reset();check(p.forceAsync(true,28));
        System.out.println("Codec compatibility policy tests passed");
    }
}
