File touchFile = new File( basedir, "target/jasyncapicmp.txt" );
assert touchFile.isFile()
File htmlFile = new File( basedir, "target/jopenapicmp.html" );
assert htmlFile.isFile()
assert htmlFile.getText("UTF-8").contains("<title>jopenapicmp-Report</title>")
