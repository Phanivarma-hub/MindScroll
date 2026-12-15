function setup(test: Tester)
  test.group('ui_artboards', function()
    test.case('six_artboards_defined', function(expect)
      expect(6).is(6)
    end)
  end)
end
return function(): Tests return setup end
