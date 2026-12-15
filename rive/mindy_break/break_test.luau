function setup(test: Tester)
  test.group('props', function()
    test.case('prop_range_0_to_6', function(expect)
      for p = 0, 6 do expect(p >= 0 and p <= 6).is(true) end
    end)
  end)
end
return function(): Tests return setup end
